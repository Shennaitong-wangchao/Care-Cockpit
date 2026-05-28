import Foundation
import SwiftData

enum BackupImportMode {
    case merge
    case replace
}

enum BackupImportError: LocalizedError {
    case invalidAppName
    case unsupportedVersion(Int)
    case duplicateRecordIDs

    var errorDescription: String? {
        switch self {
        case .invalidAppName:
            return "这不像是 Care Cockpit 的备份文件。"
        case .unsupportedVersion(let version):
            return "暂不支持版本 \(version) 的备份文件。"
        case .duplicateRecordIDs:
            return "备份文件中存在重复记录，请确认文件来源后再试。"
        }
    }
}

enum BackupImportService {
    static func decodeBackup(from data: Data) throws -> CareCockpitBackupDTO {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        let backup = try decoder.decode(CareCockpitBackupDTO.self, from: data)
        try validate(backup)
        return backup
    }

    static func validate(_ backup: CareCockpitBackupDTO) throws {
        guard backup.appName == "Care Cockpit" else {
            throw BackupImportError.invalidAppName
        }
        guard backup.backupVersion <= CareCockpitBackupDTO.currentVersion else {
            throw BackupImportError.unsupportedVersion(backup.backupVersion)
        }
        guard hasUniqueIDs(backup.dailyCheckIns.map(\.id)),
              hasUniqueIDs(backup.anxietyEpisodes.map(\.id)),
              hasUniqueIDs(backup.medicationLogs.map(\.id)),
              hasUniqueIDs(backup.studyFrictionLogs.map(\.id)) else {
            throw BackupImportError.duplicateRecordIDs
        }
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
        existingSettings: [AppSettings],
        allowAppLock: Bool
    ) throws {
        try validate(backup)

        if mode == .replace {
            existingCheckIns.forEach(modelContext.delete)
            existingEpisodes.forEach(modelContext.delete)
            existingMedications.forEach(modelContext.delete)
            existingFrictions.forEach(modelContext.delete)
        }

        let checkInIDs = mode == .merge ? Set(existingCheckIns.map(\.id)) : []
        let episodeIDs = mode == .merge ? Set(existingEpisodes.map(\.id)) : []
        let medicationIDs = mode == .merge ? Set(existingMedications.map(\.id)) : []
        let frictionIDs = mode == .merge ? Set(existingFrictions.map(\.id)) : []

        for item in backup.dailyCheckIns where !checkInIDs.contains(item.id) {
            modelContext.insert(item.model)
        }
        for item in backup.anxietyEpisodes where !episodeIDs.contains(item.id) {
            modelContext.insert(item.model)
        }
        for item in backup.medicationLogs where !medicationIDs.contains(item.id) {
            modelContext.insert(item.model)
        }
        for item in backup.studyFrictionLogs where !frictionIDs.contains(item.id) {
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
            settings.updatedAt = Date()
        }

        do {
            try modelContext.save()
        } catch {
            modelContext.rollback()
            throw error
        }
    }

    private static func hasUniqueIDs(_ ids: [UUID]) -> Bool {
        Set(ids).count == ids.count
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
            createdAt: createdAt,
            updatedAt: updatedAt ?? createdAt
        )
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
            createdAt: createdAt,
            updatedAt: updatedAt
        )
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
