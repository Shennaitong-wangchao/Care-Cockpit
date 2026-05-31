import Foundation
import SwiftData

enum BackupImportMode {
    case merge
    case replace
}

enum BackupImportError: LocalizedError, Equatable {
    case invalidAppName
    case unsupportedVersion(Int)
    case duplicateRecordIDs
    case corruptFile
    case noImportableContent

    var errorDescription: String? {
        switch self {
        case .invalidAppName:
            return "这不是 Care Cockpit 的备份文件。"
        case .unsupportedVersion(let version):
            return "备份版本 \(version) 暂不支持。"
        case .duplicateRecordIDs:
            return "备份文件里有重复记录，确认一下文件来源再试。"
        case .corruptFile:
            return "文件损坏或格式错误。"
        case .noImportableContent:
            return "备份文件里没有可以导入的记录。"
        }
    }
}

struct BackupImportPreflight: Equatable {
    var metadata: BackupMetadata
    var recordCounts: BackupRecordCounts
    var hasSettings: Bool
    var hasSampleData: Bool
    var isUnsupportedVersion: Bool
    var duplicateDailyCheckIns: Int
    var duplicateAnxietyEpisodes: Int
    var duplicateMedicationLogs: Int
    var duplicateStudyFrictionLogs: Int
    var duplicateSleepSessions: Int
    var duplicateMedicationItems: Int

    var totalPotentialDuplicates: Int {
        duplicateDailyCheckIns + duplicateAnxietyEpisodes + duplicateMedicationLogs + duplicateStudyFrictionLogs + duplicateSleepSessions + duplicateMedicationItems
    }
}

enum BackupImportService {
    static func decodeBackup(from data: Data) throws -> CareCockpitBackupDTO {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        do {
            let backup = try decoder.decode(CareCockpitBackupDTO.self, from: data)
            try validate(backup)
            return backup
        } catch let error as BackupImportError {
            throw error
        } catch {
            throw BackupImportError.corruptFile
        }
    }

    static func validate(_ backup: CareCockpitBackupDTO) throws {
        let metadata = backup.effectiveMetadata
        guard backup.appName == AppConstants.appName || metadata.appName == AppConstants.appName else {
            throw BackupImportError.invalidAppName
        }
        guard metadata.backupVersion <= CareCockpitBackupDTO.currentVersion else {
            throw BackupImportError.unsupportedVersion(metadata.backupVersion)
        }
        guard hasUniqueIDs(backup.dailyCheckIns.map(\.id)),
              hasUniqueIDs(backup.anxietyEpisodes.map(\.id)),
              hasUniqueIDs(backup.medicationLogs.map(\.id)),
              hasUniqueIDs(backup.studyFrictionLogs.map(\.id)),
              hasUniqueIDs(backup.sleepSessions.map(\.id)),
              hasUniqueIDs(backup.medicationItems.map(\.id)) else {
            throw BackupImportError.duplicateRecordIDs
        }
        guard backup.totalRecordCount > 0 || backup.hasImportableSettings else {
            throw BackupImportError.noImportableContent
        }
    }

    static func preflight(
        _ backup: CareCockpitBackupDTO,
        existingCheckIns: [DailyCheckIn] = [],
        existingEpisodes: [AnxietyEpisode] = [],
        existingMedications: [MedicationLog] = [],
        existingFrictions: [StudyFrictionLog] = [],
        existingSleepSessions: [SleepSession] = [],
        existingMedicationItems: [MedicationItem] = []
    ) -> BackupImportPreflight {
        let metadata = backup.effectiveMetadata
        return BackupImportPreflight(
            metadata: metadata,
            recordCounts: metadata.recordCounts,
            hasSettings: backup.hasImportableSettings,
            hasSampleData: containsSampleData(backup),
            isUnsupportedVersion: metadata.backupVersion > CareCockpitBackupDTO.currentVersion,
            duplicateDailyCheckIns: backup.dailyCheckIns.filter { containsDuplicate($0, in: existingCheckIns) }.count,
            duplicateAnxietyEpisodes: backup.anxietyEpisodes.filter { containsDuplicate($0, in: existingEpisodes) }.count,
            duplicateMedicationLogs: backup.medicationLogs.filter { containsDuplicate($0, in: existingMedications) }.count,
            duplicateStudyFrictionLogs: backup.studyFrictionLogs.filter { containsDuplicate($0, in: existingFrictions) }.count,
            duplicateSleepSessions: backup.sleepSessions.filter { containsDuplicate($0, in: existingSleepSessions) }.count,
            duplicateMedicationItems: backup.medicationItems.filter { containsDuplicate($0, in: existingMedicationItems) }.count
        )
    }

    @MainActor
    static func apply(
        _ backup: CareCockpitBackupDTO,
        mode: BackupImportMode,
        modelContext: ModelContext,
        existingCheckIns: [DailyCheckIn],
        existingEpisodes: [AnxietyEpisode],
        existingMedications: [MedicationLog],
        existingFrictions: [StudyFrictionLog],
        existingSleepSessions: [SleepSession] = [],
        existingMedicationItems: [MedicationItem] = [],
        existingSettings: [AppSettings],
        existingSafetyCards: [SafetyCard] = [],
        existingEmergencyInfoCards: [EmergencyInfoCard] = [],
        existingExportProfiles: [ExportProfile] = [],
        allowAppLock: Bool,
        saveSafetyPlan: ((SafetyPlanDTO) -> Void)? = nil,
        saveReminderSettings: ((ReminderSettingsDTO) -> Void)? = nil
    ) throws {
        try validate(backup)

        if mode == .replace {
            existingCheckIns.forEach(modelContext.delete)
            existingEpisodes.forEach(modelContext.delete)
            existingMedications.forEach(modelContext.delete)
            existingFrictions.forEach(modelContext.delete)
            existingSleepSessions.forEach(modelContext.delete)
            existingMedicationItems.forEach(modelContext.delete)
            existingSafetyCards.forEach(modelContext.delete)
            existingEmergencyInfoCards.forEach(modelContext.delete)
            existingExportProfiles.forEach(modelContext.delete)
        }

        let checkInIDs = mode == .merge ? Set(existingCheckIns.map(\.id)) : []
        let episodeIDs = mode == .merge ? Set(existingEpisodes.map(\.id)) : []
        let medicationIDs = mode == .merge ? Set(existingMedications.map(\.id)) : []
        let frictionIDs = mode == .merge ? Set(existingFrictions.map(\.id)) : []
        let sleepIDs = mode == .merge ? Set(existingSleepSessions.map(\.id)) : []
        let medicationItemIDs = mode == .merge ? Set(existingMedicationItems.map(\.id)) : []
        // v6 新模型 merge 用 ID 去重即可（配置/单例式数据，无内容指纹去重需求）。
        let safetyCardIDs = mode == .merge ? Set(existingSafetyCards.map(\.id)) : []
        let emergencyInfoCardIDs = mode == .merge ? Set(existingEmergencyInfoCards.map(\.id)) : []
        let exportProfileIDs = mode == .merge ? Set(existingExportProfiles.map(\.id)) : []
        let checkInKeys = mode == .merge ? Set(existingCheckIns.map { DailyCheckInDedupKey($0) }) : []
        let episodeKeys = mode == .merge ? Set(existingEpisodes.map { AnxietyEpisodeDedupKey($0) }) : []
        let medicationKeys = mode == .merge ? Set(existingMedications.map { MedicationLogDedupKey($0) }) : []
        let frictionKeys = mode == .merge ? Set(existingFrictions.map { StudyFrictionLogDedupKey($0) }) : []
        let sleepKeys = mode == .merge ? Set(existingSleepSessions.map { SleepSessionDedupKey($0) }) : []
        let medicationItemKeys = mode == .merge ? Set(existingMedicationItems.map { MedicationItemDedupKey($0) }) : []

        for item in backup.dailyCheckIns where !checkInIDs.contains(item.id) && !checkInKeys.contains(DailyCheckInDedupKey(item)) {
            modelContext.insert(item.model)
        }
        for item in backup.anxietyEpisodes where !episodeIDs.contains(item.id) && !episodeKeys.contains(AnxietyEpisodeDedupKey(item)) {
            modelContext.insert(item.model)
        }
        for item in backup.medicationLogs where !medicationIDs.contains(item.id) && !medicationKeys.contains(MedicationLogDedupKey(item)) {
            modelContext.insert(item.model)
        }
        for item in backup.studyFrictionLogs where !frictionIDs.contains(item.id) && !frictionKeys.contains(StudyFrictionLogDedupKey(item)) {
            modelContext.insert(item.model)
        }
        for item in backup.sleepSessions where !sleepIDs.contains(item.id) && !sleepKeys.contains(SleepSessionDedupKey(item)) {
            modelContext.insert(item.model)
        }
        for item in backup.medicationItems where !medicationItemIDs.contains(item.id) && !medicationItemKeys.contains(MedicationItemDedupKey(item)) {
            let medicationItem = item.model
            modelContext.insert(medicationItem)
            for change in item.doseChanges {
                let doseChange = DoseChange(id: change.id, dose: change.dose, changedAt: change.changedAt, item: medicationItem)
                // 显式维护父子关系，不只依赖反向关系自动回填，保证内存对象图立即一致。
                medicationItem.doseChanges.append(doseChange)
                modelContext.insert(doseChange)
            }
        }

        // v6 新模型：merge 模式按 ID 跳过已存在项，replace 模式上面已清空，直接插入。
        for item in backup.safetyCards where !safetyCardIDs.contains(item.id) {
            modelContext.insert(item.model)
        }
        for item in backup.emergencyInfoCards where !emergencyInfoCardIDs.contains(item.id) {
            modelContext.insert(item.model)
        }
        for item in backup.exportProfiles where !exportProfileIDs.contains(item.id) {
            modelContext.insert(item.model)
        }

        if let appSettings = backup.appSettings {
            let settings = existingSettings.first ?? AppSettings(hasAcceptedDisclaimer: true)
            if existingSettings.isEmpty {
                modelContext.insert(settings)
            }
            settings.emergencyContactName = appSettings.emergencyContactName
            settings.emergencyContactPhone = appSettings.emergencyContactPhone
            settings.doctorNote = appSettings.doctorNote
            settings.hasAcceptedDisclaimer = true
            settings.isAppLockEnabled = appSettings.isAppLockEnabled && allowAppLock
            // v5 新增设置：健康数据同意开关与灰度标识随备份还原。
            settings.healthDataConsent = appSettings.healthDataConsent
            settings.featureFlags = appSettings.featureFlags
            settings.updatedAt = Date()
        }

        do {
            try modelContext.save()
            if let safetyPlan = backup.safetyPlan {
                saveSafetyPlan?(safetyPlan)
            }
            if let reminderSettings = backup.reminderSettings {
                saveReminderSettings?(reminderSettings)
            }
        } catch {
            modelContext.rollback()
            throw error
        }
    }

    private static func hasUniqueIDs(_ ids: [UUID]) -> Bool {
        Set(ids).count == ids.count
    }

    private static func containsSampleData(_ backup: CareCockpitBackupDTO) -> Bool {
        let marker = SampleDataService.marker
        return backup.dailyCheckIns.contains { $0.note.contains(marker) }
        || backup.anxietyEpisodes.contains { $0.note.contains(marker) }
        || backup.medicationLogs.contains { $0.note.contains(marker) }
        || backup.studyFrictionLogs.contains { $0.note.contains(marker) }
        || backup.sleepSessions.contains { ($0.isSampleData == true) || $0.note.contains(marker) }
        || backup.medicationItems.contains { $0.note.contains(marker) }
    }
}

private extension DailyCheckInBackupDTO {
    var model: DailyCheckIn {
        DailyCheckIn(
            id: id,
            date: date,
            moodScore: moodScore,
            anxietyScore: anxietyScore,
            energyScore: energyScore,
            sleepHours: sleepHours,
            sleepQuality: sleepQuality,
            bodyStatus: bodyStatus,
            startupDifficulty: startupDifficulty,
            note: note,
            tags: tags,
            createdAt: createdAt,
            updatedAt: updatedAt ?? createdAt
        )
    }
}

private extension SleepSessionBackupDTO {
    var model: SleepSession {
        SleepSession(
            id: id,
            startTime: startTime,
            endTime: endTime,
            durationMinutes: durationMinutes,
            sleepType: sleepType,
            sleepQuality: sleepQuality,
            wakeEnergy: wakeEnergy,
            wakeMood: wakeMood,
            preSleepState: preSleepState,
            afterWakeState: afterWakeState,
            relatedMedication: relatedMedication,
            relatedAnxiety: relatedAnxiety,
            relatedIllness: relatedIllness,
            note: note,
            isSampleData: isSampleData,
            source: source,
            externalId: externalId,
            importedAt: importedAt,
            createdAt: createdAt,
            updatedAt: updatedAt
        )
    }
}

private extension BackupImportService {
    static func containsDuplicate(_ item: DailyCheckInBackupDTO, in existing: [DailyCheckIn]) -> Bool {
        let idSet = Set(existing.map(\.id))
        guard !idSet.contains(item.id) else { return true }
        let keys = Set(existing.map { DailyCheckInDedupKey($0) })
        return keys.contains(DailyCheckInDedupKey(item))
    }

    static func containsDuplicate(_ item: AnxietyEpisodeBackupDTO, in existing: [AnxietyEpisode]) -> Bool {
        let idSet = Set(existing.map(\.id))
        guard !idSet.contains(item.id) else { return true }
        let keys = Set(existing.map { AnxietyEpisodeDedupKey($0) })
        return keys.contains(AnxietyEpisodeDedupKey(item))
    }

    static func containsDuplicate(_ item: MedicationLogBackupDTO, in existing: [MedicationLog]) -> Bool {
        let idSet = Set(existing.map(\.id))
        guard !idSet.contains(item.id) else { return true }
        let keys = Set(existing.map { MedicationLogDedupKey($0) })
        return keys.contains(MedicationLogDedupKey(item))
    }

    static func containsDuplicate(_ item: StudyFrictionLogBackupDTO, in existing: [StudyFrictionLog]) -> Bool {
        let idSet = Set(existing.map(\.id))
        guard !idSet.contains(item.id) else { return true }
        let keys = Set(existing.map { StudyFrictionLogDedupKey($0) })
        return keys.contains(StudyFrictionLogDedupKey(item))
    }

    static func containsDuplicate(_ item: SleepSessionBackupDTO, in existing: [SleepSession]) -> Bool {
        let idSet = Set(existing.map(\.id))
        guard !idSet.contains(item.id) else { return true }
        let keys = Set(existing.map { SleepSessionDedupKey($0) })
        return keys.contains(SleepSessionDedupKey(item))
    }

    static func containsDuplicate(_ item: MedicationItemBackupDTO, in existing: [MedicationItem]) -> Bool {
        let idSet = Set(existing.map(\.id))
        guard !idSet.contains(item.id) else { return true }
        let keys = Set(existing.map { MedicationItemDedupKey($0) })
        return keys.contains(MedicationItemDedupKey(item))
    }
}

private struct DailyCheckInDedupKey: Hashable {
    var date: Date
    var moodScore: Int
    var anxietyScore: Int
    var energyScore: Int
    var sleepHours: Double
    var sleepQuality: Int
    var bodyStatus: String?
    var startupDifficulty: Int
    var note: String

    init(_ model: DailyCheckIn) {
        date = model.date
        moodScore = model.moodScore
        anxietyScore = model.anxietyScore
        energyScore = model.energyScore
        sleepHours = model.sleepHours
        sleepQuality = model.sleepQuality
        bodyStatus = model.bodyStatus
        startupDifficulty = model.startupDifficulty
        note = model.note
    }

    init(_ dto: DailyCheckInBackupDTO) {
        date = dto.date
        moodScore = dto.moodScore
        anxietyScore = dto.anxietyScore
        energyScore = dto.energyScore
        sleepHours = dto.sleepHours
        sleepQuality = dto.sleepQuality
        bodyStatus = dto.bodyStatus
        startupDifficulty = dto.startupDifficulty
        note = dto.note
    }
}

private struct AnxietyEpisodeDedupKey: Hashable {
    var startTime: Date
    var intensity: Int
    var symptoms: [String]
    var triggers: [String]
    var medicationTaken: Bool
    var note: String

    init(_ model: AnxietyEpisode) {
        startTime = model.startTime
        intensity = model.intensity
        symptoms = model.symptoms.sorted()
        triggers = model.triggers.sorted()
        medicationTaken = model.medicationTaken
        note = model.note
    }

    init(_ dto: AnxietyEpisodeBackupDTO) {
        startTime = dto.startTime
        intensity = dto.intensity
        symptoms = dto.symptoms.sorted()
        triggers = dto.triggers.sorted()
        medicationTaken = dto.medicationTaken
        note = dto.note
    }
}

private struct MedicationLogDedupKey: Hashable {
    var time: Date
    var medicineName: String
    var doseText: String
    var reason: String
    var sedationLevel: Int
    var sideEffects: [String]
    var note: String

    init(_ model: MedicationLog) {
        time = model.time
        medicineName = model.medicineName
        doseText = model.doseText
        reason = model.reason
        sedationLevel = model.sedationLevel
        sideEffects = model.sideEffects.sorted()
        note = model.note
    }

    init(_ dto: MedicationLogBackupDTO) {
        time = dto.time
        medicineName = dto.medicineName
        doseText = dto.doseText
        reason = dto.reason
        sedationLevel = dto.sedationLevel
        sideEffects = dto.sideEffects.sorted()
        note = dto.note
    }
}

private struct StudyFrictionLogDedupKey: Hashable {
    var time: Date
    var subject: String?
    var plannedTask: String
    var frictionTypes: [String]
    var minimumNextStep: String
    var completedMinimumStep: Bool
    var note: String

    init(_ model: StudyFrictionLog) {
        time = model.time
        subject = model.subject
        plannedTask = model.plannedTask
        frictionTypes = model.frictionTypes.sorted()
        minimumNextStep = model.minimumNextStep
        completedMinimumStep = model.completedMinimumStep
        note = model.note
    }

    init(_ dto: StudyFrictionLogBackupDTO) {
        time = dto.time
        subject = dto.subject
        plannedTask = dto.plannedTask
        frictionTypes = dto.frictionTypes.sorted()
        minimumNextStep = dto.minimumNextStep
        completedMinimumStep = dto.completedMinimumStep
        note = dto.note
    }
}

private struct SleepSessionDedupKey: Hashable {
    var startTime: Date
    var endTime: Date?
    var sleepType: String
    var sleepQuality: Int
    var wakeEnergy: Int
    var wakeMood: Int
    var preSleepState: [String]
    var afterWakeState: [String]
    var relatedMedication: Bool
    var relatedAnxiety: Bool
    var relatedIllness: Bool
    var note: String

    init(_ model: SleepSession) {
        startTime = model.startTime
        endTime = model.endTime
        sleepType = model.sleepType
        sleepQuality = model.sleepQuality
        wakeEnergy = model.wakeEnergy
        wakeMood = model.wakeMood
        preSleepState = model.preSleepState.sorted()
        afterWakeState = model.afterWakeState.sorted()
        relatedMedication = model.relatedMedication
        relatedAnxiety = model.relatedAnxiety
        relatedIllness = model.relatedIllness
        note = model.note
    }

    init(_ dto: SleepSessionBackupDTO) {
        startTime = dto.startTime
        endTime = dto.endTime
        sleepType = dto.sleepType
        sleepQuality = dto.sleepQuality
        wakeEnergy = dto.wakeEnergy
        wakeMood = dto.wakeMood
        preSleepState = dto.preSleepState.sorted()
        afterWakeState = dto.afterWakeState.sorted()
        relatedMedication = dto.relatedMedication
        relatedAnxiety = dto.relatedAnxiety
        relatedIllness = dto.relatedIllness
        note = dto.note
    }
}

private extension AnxietyEpisodeBackupDTO {
    var model: AnxietyEpisode {
        AnxietyEpisode(
            id: id,
            startTime: startTime,
            endTime: endTime,
            intensity: intensity,
            symptoms: symptoms,
            triggers: triggers,
            copingActions: copingActions,
            medicationTaken: medicationTaken,
            note: note,
            tags: tags,
            createdAt: createdAt,
            updatedAt: updatedAt
        )
    }
}

private extension MedicationLogBackupDTO {
    var model: MedicationLog {
        MedicationLog(
            id: id,
            time: time,
            medicineName: medicineName,
            doseText: doseText,
            reason: reason,
            effectOnsetMinutes: effectOnsetMinutes,
            sedationLevel: sedationLevel,
            sedationDurationHours: sedationDurationHours,
            sideEffects: sideEffects,
            note: note,
            tags: tags,
            createdAt: createdAt,
            updatedAt: updatedAt
        )
    }
}

private extension MedicationItemBackupDTO {
    // dose 历史在 apply 里单独 insert 并回填 item 关系，这里只建主条目。
    var model: MedicationItem {
        MedicationItem(
            id: id,
            name: name,
            currentDose: currentDose,
            note: note,
            isArchived: isArchived,
            sortOrder: sortOrder,
            createdAt: createdAt,
            updatedAt: updatedAt
        )
    }
}

private struct MedicationItemDedupKey: Hashable {
    var name: String
    var currentDose: String
    var note: String
    var isArchived: Bool

    init(_ model: MedicationItem) {
        name = model.name
        currentDose = model.currentDose
        note = model.note
        isArchived = model.isArchived
    }

    init(_ dto: MedicationItemBackupDTO) {
        name = dto.name
        currentDose = dto.currentDose
        note = dto.note
        isArchived = dto.isArchived
    }
}

private extension StudyFrictionLogBackupDTO {
    var model: StudyFrictionLog {
        StudyFrictionLog(
            id: id,
            time: time,
            subject: subject,
            plannedTask: plannedTask,
            frictionTypes: frictionTypes,
            minimumNextStep: minimumNextStep,
            completedMinimumStep: completedMinimumStep,
            note: note,
            createdAt: createdAt,
            updatedAt: updatedAt
        )
    }
}
