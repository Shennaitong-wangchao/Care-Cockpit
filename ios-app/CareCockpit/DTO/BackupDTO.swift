import Foundation

struct BackupRecordCounts: Codable, Equatable {
    var dailyCheckIns: Int
    var anxietyEpisodes: Int
    var medicationLogs: Int
    var studyFrictionLogs: Int
    var sleepSessions: Int
    var medicationItems: Int

    var total: Int {
        dailyCheckIns + anxietyEpisodes + medicationLogs + studyFrictionLogs + sleepSessions + medicationItems
    }

    init(
        dailyCheckIns: Int,
        anxietyEpisodes: Int,
        medicationLogs: Int,
        studyFrictionLogs: Int,
        sleepSessions: Int = 0,
        medicationItems: Int = 0
    ) {
        self.dailyCheckIns = dailyCheckIns
        self.anxietyEpisodes = anxietyEpisodes
        self.medicationLogs = medicationLogs
        self.studyFrictionLogs = studyFrictionLogs
        self.sleepSessions = sleepSessions
        self.medicationItems = medicationItems
    }

    private enum CodingKeys: String, CodingKey {
        case dailyCheckIns
        case anxietyEpisodes
        case medicationLogs
        case studyFrictionLogs
        case sleepSessions
        case medicationItems
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        dailyCheckIns = try container.decode(Int.self, forKey: .dailyCheckIns)
        anxietyEpisodes = try container.decode(Int.self, forKey: .anxietyEpisodes)
        medicationLogs = try container.decode(Int.self, forKey: .medicationLogs)
        studyFrictionLogs = try container.decode(Int.self, forKey: .studyFrictionLogs)
        sleepSessions = try container.decodeIfPresent(Int.self, forKey: .sleepSessions) ?? 0
        medicationItems = try container.decodeIfPresent(Int.self, forKey: .medicationItems) ?? 0
    }
}

struct BackupMetadata: Codable, Equatable {
    var appName: String
    var backupVersion: Int
    var exportedAt: Date
    var appBuildVersion: String?
    var schemaVersion: Int
    var deviceName: String?
    var recordCounts: BackupRecordCounts
    var checksum: String?
}

struct CareCockpitBackupDTO: Codable {
    static let currentVersion = AppConstants.backupVersion

    var appName: String
    var backupVersion: Int
    var exportedAt: Date
    var appBuildVersion: String?
    var schemaVersion: Int?
    var deviceName: String?
    var recordCounts: BackupRecordCounts?
    var checksum: String?
    var metadata: BackupMetadata?
    var dailyCheckIns: [DailyCheckInBackupDTO]
    var anxietyEpisodes: [AnxietyEpisodeBackupDTO]
    var medicationLogs: [MedicationLogBackupDTO]
    var studyFrictionLogs: [StudyFrictionLogBackupDTO]
    var sleepSessions: [SleepSessionBackupDTO]
    var medicationItems: [MedicationItemBackupDTO]
    var appSettings: AppSettingsBackupDTO?
    var safetyPlan: SafetyPlanDTO?
    var reminderSettings: ReminderSettingsDTO?
    // v6 新增：D5 安全卡片 / D6 离线急救信息卡 / C4 导出档案。缺失即取空数组（兼容 v1–v5）。
    var safetyCards: [SafetyCardBackupDTO]
    var emergencyInfoCards: [EmergencyInfoCardBackupDTO]
    var exportProfiles: [ExportProfileBackupDTO]

    private enum CodingKeys: String, CodingKey {
        case appName
        case backupVersion
        case exportedAt
        case appBuildVersion
        case schemaVersion
        case deviceName
        case recordCounts
        case checksum
        case metadata
        case dailyCheckIns
        case anxietyEpisodes
        case medicationLogs
        case studyFrictionLogs
        case sleepSessions
        case medicationItems
        case appSettings
        case safetyPlan
        case reminderSettings
        case safetyCards
        case emergencyInfoCards
        case exportProfiles
    }

    init(
        appName: String = AppConstants.appName,
        backupVersion: Int = CareCockpitBackupDTO.currentVersion,
        exportedAt: Date = Date(),
        appBuildVersion: String? = nil,
        schemaVersion: Int = AppConstants.schemaVersion,
        deviceName: String? = nil,
        checksum: String? = nil,
        dailyCheckIns: [DailyCheckInBackupDTO],
        anxietyEpisodes: [AnxietyEpisodeBackupDTO],
        medicationLogs: [MedicationLogBackupDTO],
        studyFrictionLogs: [StudyFrictionLogBackupDTO],
        sleepSessions: [SleepSessionBackupDTO] = [],
        medicationItems: [MedicationItemBackupDTO] = [],
        appSettings: AppSettingsBackupDTO?,
        safetyPlan: SafetyPlanDTO? = nil,
        reminderSettings: ReminderSettingsDTO? = nil,
        safetyCards: [SafetyCardBackupDTO] = [],
        emergencyInfoCards: [EmergencyInfoCardBackupDTO] = [],
        exportProfiles: [ExportProfileBackupDTO] = []
    ) {
        self.appName = appName
        self.backupVersion = backupVersion
        self.exportedAt = exportedAt
        self.appBuildVersion = appBuildVersion
        self.schemaVersion = schemaVersion
        self.deviceName = deviceName
        self.checksum = checksum
        let counts = BackupRecordCounts(
            dailyCheckIns: dailyCheckIns.count,
            anxietyEpisodes: anxietyEpisodes.count,
            medicationLogs: medicationLogs.count,
            studyFrictionLogs: studyFrictionLogs.count,
            sleepSessions: sleepSessions.count,
            medicationItems: medicationItems.count
        )
        self.recordCounts = counts
        self.dailyCheckIns = dailyCheckIns
        self.anxietyEpisodes = anxietyEpisodes
        self.medicationLogs = medicationLogs
        self.studyFrictionLogs = studyFrictionLogs
        self.sleepSessions = sleepSessions
        self.medicationItems = medicationItems
        self.appSettings = appSettings
        self.safetyPlan = safetyPlan
        self.reminderSettings = reminderSettings
        self.safetyCards = safetyCards
        self.emergencyInfoCards = emergencyInfoCards
        self.exportProfiles = exportProfiles
        self.metadata = BackupMetadata(
            appName: appName,
            backupVersion: backupVersion,
            exportedAt: exportedAt,
            appBuildVersion: appBuildVersion,
            schemaVersion: schemaVersion,
            deviceName: deviceName,
            recordCounts: counts,
            checksum: checksum
        )
    }

    var totalRecordCount: Int {
        dailyCheckIns.count + anxietyEpisodes.count + medicationLogs.count + studyFrictionLogs.count + sleepSessions.count + medicationItems.count
    }

    var effectiveMetadata: BackupMetadata {
        metadata ?? BackupMetadata(
            appName: appName,
            backupVersion: backupVersion,
            exportedAt: exportedAt,
            appBuildVersion: appBuildVersion,
            schemaVersion: schemaVersion ?? AppConstants.schemaVersion,
            deviceName: deviceName,
            recordCounts: recordCounts ?? BackupRecordCounts(
                dailyCheckIns: dailyCheckIns.count,
                anxietyEpisodes: anxietyEpisodes.count,
                medicationLogs: medicationLogs.count,
                studyFrictionLogs: studyFrictionLogs.count,
                sleepSessions: sleepSessions.count,
                medicationItems: medicationItems.count
            ),
            checksum: checksum
        )
    }

    var hasImportableSettings: Bool {
        appSettings != nil || safetyPlan != nil || reminderSettings != nil
            || !safetyCards.isEmpty || !emergencyInfoCards.isEmpty || !exportProfiles.isEmpty
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        appName = try container.decode(String.self, forKey: .appName)
        backupVersion = try container.decode(Int.self, forKey: .backupVersion)
        exportedAt = try container.decode(Date.self, forKey: .exportedAt)
        appBuildVersion = try container.decodeIfPresent(String.self, forKey: .appBuildVersion)
        schemaVersion = try container.decodeIfPresent(Int.self, forKey: .schemaVersion)
        deviceName = try container.decodeIfPresent(String.self, forKey: .deviceName)
        recordCounts = try container.decodeIfPresent(BackupRecordCounts.self, forKey: .recordCounts)
        checksum = try container.decodeIfPresent(String.self, forKey: .checksum)
        metadata = try container.decodeIfPresent(BackupMetadata.self, forKey: .metadata)
        dailyCheckIns = try container.decode([DailyCheckInBackupDTO].self, forKey: .dailyCheckIns)
        anxietyEpisodes = try container.decode([AnxietyEpisodeBackupDTO].self, forKey: .anxietyEpisodes)
        medicationLogs = try container.decode([MedicationLogBackupDTO].self, forKey: .medicationLogs)
        studyFrictionLogs = try container.decode([StudyFrictionLogBackupDTO].self, forKey: .studyFrictionLogs)
        sleepSessions = try container.decodeIfPresent([SleepSessionBackupDTO].self, forKey: .sleepSessions) ?? []
        medicationItems = try container.decodeIfPresent([MedicationItemBackupDTO].self, forKey: .medicationItems) ?? []
        appSettings = try container.decodeIfPresent(AppSettingsBackupDTO.self, forKey: .appSettings)
        safetyPlan = try container.decodeIfPresent(SafetyPlanDTO.self, forKey: .safetyPlan)
        reminderSettings = try container.decodeIfPresent(ReminderSettingsDTO.self, forKey: .reminderSettings)
        // v6 新字段缺失即取 []：兼容 v1–v5 旧备份（无 safetyCards/emergencyInfoCards/exportProfiles）。
        safetyCards = try container.decodeIfPresent([SafetyCardBackupDTO].self, forKey: .safetyCards) ?? []
        emergencyInfoCards = try container.decodeIfPresent([EmergencyInfoCardBackupDTO].self, forKey: .emergencyInfoCards) ?? []
        exportProfiles = try container.decodeIfPresent([ExportProfileBackupDTO].self, forKey: .exportProfiles) ?? []
    }
}

struct DailyCheckInBackupDTO: Codable, Identifiable {
    var id: UUID
    var date: Date
    var moodScore: Int
    var anxietyScore: Int
    var energyScore: Int
    var sleepHours: Double
    var sleepQuality: Int
    var bodyStatus: String?
    var startupDifficulty: Int
    var note: String
    // v5 新增：用户自定义标签（B6）。
    var tags: [String]
    var createdAt: Date
    var updatedAt: Date?

    private enum CodingKeys: String, CodingKey {
        case id, date, moodScore, anxietyScore, energyScore, sleepHours, sleepQuality
        case bodyStatus, startupDifficulty, note, tags, createdAt, updatedAt
    }

    init(_ model: DailyCheckIn) {
        id = model.id
        date = model.date
        moodScore = model.moodScore
        anxietyScore = model.anxietyScore
        energyScore = model.energyScore
        sleepHours = model.sleepHours
        sleepQuality = model.sleepQuality
        bodyStatus = model.bodyStatus
        startupDifficulty = model.startupDifficulty
        note = model.note
        tags = model.tags
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        date = try container.decode(Date.self, forKey: .date)
        moodScore = try container.decode(Int.self, forKey: .moodScore)
        anxietyScore = try container.decode(Int.self, forKey: .anxietyScore)
        energyScore = try container.decode(Int.self, forKey: .energyScore)
        sleepHours = try container.decode(Double.self, forKey: .sleepHours)
        sleepQuality = try container.decode(Int.self, forKey: .sleepQuality)
        bodyStatus = try container.decodeIfPresent(String.self, forKey: .bodyStatus)
        startupDifficulty = try container.decode(Int.self, forKey: .startupDifficulty)
        note = try container.decode(String.self, forKey: .note)
        // v5 新字段缺失即取 []：兼容旧备份。
        tags = try container.decodeIfPresent([String].self, forKey: .tags) ?? []
        createdAt = try container.decode(Date.self, forKey: .createdAt)
        updatedAt = try container.decodeIfPresent(Date.self, forKey: .updatedAt)
    }
}

struct AnxietyEpisodeBackupDTO: Codable, Identifiable {
    var id: UUID
    var startTime: Date
    var endTime: Date?
    var intensity: Int
    var symptoms: [String]
    var triggers: [String]
    var copingActions: [String]
    var medicationTaken: Bool
    var note: String
    // v5 新增：用户自定义标签（B6）。
    var tags: [String]
    var createdAt: Date
    var updatedAt: Date?

    private enum CodingKeys: String, CodingKey {
        case id, startTime, endTime, intensity, symptoms, triggers, copingActions
        case medicationTaken, note, tags, createdAt, updatedAt
    }

    init(_ model: AnxietyEpisode) {
        id = model.id
        startTime = model.startTime
        endTime = model.endTime
        intensity = model.intensity
        symptoms = model.symptoms
        triggers = model.triggers
        copingActions = model.copingActions
        medicationTaken = model.medicationTaken
        note = model.note
        tags = model.tags
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        startTime = try container.decode(Date.self, forKey: .startTime)
        endTime = try container.decodeIfPresent(Date.self, forKey: .endTime)
        intensity = try container.decode(Int.self, forKey: .intensity)
        symptoms = try container.decodeIfPresent([String].self, forKey: .symptoms) ?? []
        triggers = try container.decodeIfPresent([String].self, forKey: .triggers) ?? []
        copingActions = try container.decodeIfPresent([String].self, forKey: .copingActions) ?? []
        medicationTaken = try container.decode(Bool.self, forKey: .medicationTaken)
        note = try container.decode(String.self, forKey: .note)
        // v5 新字段缺失即取 []：兼容旧备份。
        tags = try container.decodeIfPresent([String].self, forKey: .tags) ?? []
        createdAt = try container.decode(Date.self, forKey: .createdAt)
        updatedAt = try container.decodeIfPresent(Date.self, forKey: .updatedAt)
    }
}

struct MedicationLogBackupDTO: Codable, Identifiable {
    var id: UUID
    var time: Date
    var medicineName: String
    var doseText: String
    var reason: String
    var effectOnsetMinutes: Int?
    var sedationLevel: Int
    var sedationDurationHours: Double?
    var sideEffects: [String]
    var note: String
    // v5 新增：用户自定义标签（B6）。
    var tags: [String]
    var createdAt: Date
    var updatedAt: Date?

    private enum CodingKeys: String, CodingKey {
        case id, time, medicineName, doseText, reason, effectOnsetMinutes
        case sedationLevel, sedationDurationHours, sideEffects, note, tags, createdAt, updatedAt
    }

    init(_ model: MedicationLog) {
        id = model.id
        time = model.time
        medicineName = model.medicineName
        doseText = model.doseText
        reason = model.reason
        effectOnsetMinutes = model.effectOnsetMinutes
        sedationLevel = model.sedationLevel
        sedationDurationHours = model.sedationDurationHours
        sideEffects = model.sideEffects
        note = model.note
        tags = model.tags
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        time = try container.decode(Date.self, forKey: .time)
        medicineName = try container.decode(String.self, forKey: .medicineName)
        doseText = try container.decode(String.self, forKey: .doseText)
        reason = try container.decode(String.self, forKey: .reason)
        effectOnsetMinutes = try container.decodeIfPresent(Int.self, forKey: .effectOnsetMinutes)
        sedationLevel = try container.decode(Int.self, forKey: .sedationLevel)
        sedationDurationHours = try container.decodeIfPresent(Double.self, forKey: .sedationDurationHours)
        sideEffects = try container.decodeIfPresent([String].self, forKey: .sideEffects) ?? []
        note = try container.decode(String.self, forKey: .note)
        // v5 新字段缺失即取 []：兼容旧备份。
        tags = try container.decodeIfPresent([String].self, forKey: .tags) ?? []
        createdAt = try container.decode(Date.self, forKey: .createdAt)
        updatedAt = try container.decodeIfPresent(Date.self, forKey: .updatedAt)
    }
}

struct StudyFrictionLogBackupDTO: Codable, Identifiable {
    var id: UUID
    var time: Date
    var subject: String?
    var plannedTask: String
    var frictionTypes: [String]
    var minimumNextStep: String
    var completedMinimumStep: Bool
    var note: String
    var createdAt: Date
    var updatedAt: Date?

    init(_ model: StudyFrictionLog) {
        id = model.id
        time = model.time
        subject = model.subject
        plannedTask = model.plannedTask
        frictionTypes = model.frictionTypes
        minimumNextStep = model.minimumNextStep
        completedMinimumStep = model.completedMinimumStep
        note = model.note
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }
}

struct DoseChangeBackupDTO: Codable, Identifiable {
    var id: UUID
    var dose: String
    var changedAt: Date

    init(_ model: DoseChange) {
        id = model.id
        dose = model.dose
        changedAt = model.changedAt
    }
}

struct MedicationItemBackupDTO: Codable, Identifiable {
    var id: UUID
    var name: String
    var currentDose: String
    var note: String
    var isArchived: Bool
    var sortOrder: Int
    var createdAt: Date
    var updatedAt: Date?
    var doseChanges: [DoseChangeBackupDTO]

    init(_ model: MedicationItem) {
        id = model.id
        name = model.name
        currentDose = model.currentDose
        note = model.note
        isArchived = model.isArchived
        sortOrder = model.sortOrder
        createdAt = model.createdAt
        updatedAt = model.updatedAt
        doseChanges = model.sortedDoseHistory.map(DoseChangeBackupDTO.init)
    }
}

struct SleepSessionBackupDTO: Codable, Identifiable {
    var id: UUID
    var startTime: Date
    var endTime: Date?
    var durationMinutes: Int?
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
    var isSampleData: Bool?
    // v5 新增：来源/外部 ID/导入时间，服务 A1 睡眠导入去重。
    var source: SleepSource
    var externalId: String?
    var importedAt: Date?
    var createdAt: Date
    var updatedAt: Date?

    private enum CodingKeys: String, CodingKey {
        case id, startTime, endTime, durationMinutes, sleepType, sleepQuality
        case wakeEnergy, wakeMood, preSleepState, afterWakeState
        case relatedMedication, relatedAnxiety, relatedIllness, note, isSampleData
        case source, externalId, importedAt, createdAt, updatedAt
    }

    init(_ model: SleepSession) {
        id = model.id
        startTime = model.startTime
        endTime = model.endTime
        durationMinutes = model.effectiveDurationMinutes
        sleepType = model.sleepType
        sleepQuality = model.sleepQuality
        wakeEnergy = model.wakeEnergy
        wakeMood = model.wakeMood
        preSleepState = model.preSleepState
        afterWakeState = model.afterWakeState
        relatedMedication = model.relatedMedication
        relatedAnxiety = model.relatedAnxiety
        relatedIllness = model.relatedIllness
        note = model.note
        isSampleData = model.isSampleData
        source = model.source
        externalId = model.externalId
        importedAt = model.importedAt
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        startTime = try container.decode(Date.self, forKey: .startTime)
        endTime = try container.decodeIfPresent(Date.self, forKey: .endTime)
        durationMinutes = try container.decodeIfPresent(Int.self, forKey: .durationMinutes)
        sleepType = try container.decode(String.self, forKey: .sleepType)
        sleepQuality = try container.decode(Int.self, forKey: .sleepQuality)
        wakeEnergy = try container.decode(Int.self, forKey: .wakeEnergy)
        wakeMood = try container.decode(Int.self, forKey: .wakeMood)
        preSleepState = try container.decodeIfPresent([String].self, forKey: .preSleepState) ?? []
        afterWakeState = try container.decodeIfPresent([String].self, forKey: .afterWakeState) ?? []
        relatedMedication = try container.decode(Bool.self, forKey: .relatedMedication)
        relatedAnxiety = try container.decode(Bool.self, forKey: .relatedAnxiety)
        relatedIllness = try container.decode(Bool.self, forKey: .relatedIllness)
        note = try container.decode(String.self, forKey: .note)
        isSampleData = try container.decodeIfPresent(Bool.self, forKey: .isSampleData)
        // v5 新字段缺失即取默认：旧备份无 source → manual，无 externalId/importedAt → nil。
        // 用小写字符串解码并经 SleepSource.decode 兜底，兼容未知值。
        let sourceRaw = try container.decodeIfPresent(String.self, forKey: .source)
        source = sourceRaw.map(SleepSource.decode) ?? .manual
        externalId = try container.decodeIfPresent(String.self, forKey: .externalId)
        importedAt = try container.decodeIfPresent(Date.self, forKey: .importedAt)
        createdAt = try container.decode(Date.self, forKey: .createdAt)
        updatedAt = try container.decodeIfPresent(Date.self, forKey: .updatedAt)
    }
}

struct AppSettingsBackupDTO: Codable {
    var emergencyContactName: String?
    var emergencyContactPhone: String?
    var doctorNote: String?
    var hasAcceptedDisclaimer: Bool
    var isAppLockEnabled: Bool
    // v5 新增：健康数据同意开关（默认全关）与灰度模块标识。
    var healthDataConsent: HealthDataConsent
    var featureFlags: [String]
    var createdAt: Date
    var updatedAt: Date

    private enum CodingKeys: String, CodingKey {
        case emergencyContactName, emergencyContactPhone, doctorNote
        case hasAcceptedDisclaimer, isAppLockEnabled
        case healthDataConsent, featureFlags, createdAt, updatedAt
    }

    init(_ model: AppSettings) {
        emergencyContactName = model.emergencyContactName
        emergencyContactPhone = model.emergencyContactPhone
        doctorNote = model.doctorNote
        hasAcceptedDisclaimer = model.hasAcceptedDisclaimer
        isAppLockEnabled = model.isAppLockEnabled == true
        healthDataConsent = model.healthDataConsent
        featureFlags = model.featureFlags
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        emergencyContactName = try container.decodeIfPresent(String.self, forKey: .emergencyContactName)
        emergencyContactPhone = try container.decodeIfPresent(String.self, forKey: .emergencyContactPhone)
        doctorNote = try container.decodeIfPresent(String.self, forKey: .doctorNote)
        hasAcceptedDisclaimer = try container.decode(Bool.self, forKey: .hasAcceptedDisclaimer)
        isAppLockEnabled = try container.decodeIfPresent(Bool.self, forKey: .isAppLockEnabled) ?? false
        // v5 新字段缺失即取默认：旧备份无 healthDataConsent → 全关，无 featureFlags → []。
        healthDataConsent = try container.decodeIfPresent(HealthDataConsent.self, forKey: .healthDataConsent) ?? .allDisabled
        featureFlags = try container.decodeIfPresent([String].self, forKey: .featureFlags) ?? []
        createdAt = try container.decode(Date.self, forKey: .createdAt)
        updatedAt = try container.decode(Date.self, forKey: .updatedAt)
    }
}

// MARK: - v6 新模型子 DTO（D5 / D6 / C4）

// 安全卡片备份 DTO（服务 D5）。triggerTags 缺失即取 []。
struct SafetyCardBackupDTO: Codable, Identifiable, Equatable {
    var id: UUID
    var title: String
    var content: String
    var triggerTags: [String]
    var sortOrder: Int
    var createdAt: Date
    var updatedAt: Date?

    private enum CodingKeys: String, CodingKey {
        case id, title, content, triggerTags, sortOrder, createdAt, updatedAt
    }

    init(_ model: SafetyCard) {
        id = model.id
        title = model.title
        content = model.content
        triggerTags = model.triggerTags
        sortOrder = model.sortOrder
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        title = try container.decode(String.self, forKey: .title)
        content = try container.decode(String.self, forKey: .content)
        // 标签缺失即取 []：兼容字段缺失的脏数据。
        triggerTags = try container.decodeIfPresent([String].self, forKey: .triggerTags) ?? []
        sortOrder = try container.decodeIfPresent(Int.self, forKey: .sortOrder) ?? 0
        createdAt = try container.decode(Date.self, forKey: .createdAt)
        updatedAt = try container.decodeIfPresent(Date.self, forKey: .updatedAt)
    }

    var model: SafetyCard {
        SafetyCard(
            id: id,
            title: title,
            content: content,
            triggerTags: triggerTags,
            sortOrder: sortOrder,
            createdAt: createdAt,
            updatedAt: updatedAt
        )
    }
}

// 离线急救信息卡备份 DTO（服务 D6）。所有文本字段缺失即取空串。
struct EmergencyInfoCardBackupDTO: Codable, Identifiable, Equatable {
    var id: UUID
    var medicalHistory: String
    var allergies: String
    var currentMedications: String
    var emergencyContactName: String
    var emergencyContactPhone: String
    var updatedAt: Date

    private enum CodingKeys: String, CodingKey {
        case id, medicalHistory, allergies, currentMedications
        case emergencyContactName, emergencyContactPhone, updatedAt
    }

    init(_ model: EmergencyInfoCard) {
        id = model.id
        medicalHistory = model.medicalHistory
        allergies = model.allergies
        currentMedications = model.currentMedications
        emergencyContactName = model.emergencyContactName
        emergencyContactPhone = model.emergencyContactPhone
        updatedAt = model.updatedAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        medicalHistory = try container.decodeIfPresent(String.self, forKey: .medicalHistory) ?? ""
        allergies = try container.decodeIfPresent(String.self, forKey: .allergies) ?? ""
        currentMedications = try container.decodeIfPresent(String.self, forKey: .currentMedications) ?? ""
        emergencyContactName = try container.decodeIfPresent(String.self, forKey: .emergencyContactName) ?? ""
        emergencyContactPhone = try container.decodeIfPresent(String.self, forKey: .emergencyContactPhone) ?? ""
        updatedAt = try container.decode(Date.self, forKey: .updatedAt)
    }

    var model: EmergencyInfoCard {
        EmergencyInfoCard(
            id: id,
            medicalHistory: medicalHistory,
            allergies: allergies,
            currentMedications: currentMedications,
            emergencyContactName: emergencyContactName,
            emergencyContactPhone: emergencyContactPhone,
            updatedAt: updatedAt
        )
    }
}

// 导出档案备份 DTO（服务 C4）。audience/redactionLevel 用小写字符串，未知值经枚举 decode 兜底。
struct ExportProfileBackupDTO: Codable, Identifiable, Equatable {
    var id: UUID
    var audience: ExportAudience
    var redactionLevel: RedactionLevel
    var includedDataTypes: [String]
    var createdAt: Date

    private enum CodingKeys: String, CodingKey {
        case id, audience, redactionLevel, includedDataTypes, createdAt
    }

    init(_ model: ExportProfile) {
        id = model.id
        audience = model.audience
        redactionLevel = model.redactionLevel
        includedDataTypes = model.includedDataTypes
        createdAt = model.createdAt
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(UUID.self, forKey: .id)
        // 用小写字符串解码并经枚举 decode 兜底未知值（与 SleepSource 同范式），缺失取各自默认。
        let audienceRaw = try container.decodeIfPresent(String.self, forKey: .audience)
        audience = audienceRaw.map(ExportAudience.decode) ?? .myself
        let redactionRaw = try container.decodeIfPresent(String.self, forKey: .redactionLevel)
        redactionLevel = redactionRaw.map(RedactionLevel.decode) ?? .standard
        includedDataTypes = try container.decodeIfPresent([String].self, forKey: .includedDataTypes) ?? []
        createdAt = try container.decode(Date.self, forKey: .createdAt)
    }

    var model: ExportProfile {
        ExportProfile(
            id: id,
            audience: audience,
            redactionLevel: redactionLevel,
            includedDataTypes: includedDataTypes,
            createdAt: createdAt
        )
    }
}
