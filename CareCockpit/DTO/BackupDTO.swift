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
        reminderSettings: ReminderSettingsDTO? = nil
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
    var createdAt: Date
    var updatedAt: Date?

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
        createdAt = model.createdAt
        updatedAt = model.updatedAt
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
    var createdAt: Date
    var updatedAt: Date?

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
        createdAt = model.createdAt
        updatedAt = model.updatedAt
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
    var createdAt: Date
    var updatedAt: Date?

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
        createdAt = model.createdAt
        updatedAt = model.updatedAt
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
    var createdAt: Date
    var updatedAt: Date?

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
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }
}

struct AppSettingsBackupDTO: Codable {
    var emergencyContactName: String?
    var emergencyContactPhone: String?
    var doctorNote: String?
    var hasAcceptedDisclaimer: Bool
    var isAppLockEnabled: Bool
    var createdAt: Date
    var updatedAt: Date

    init(_ model: AppSettings) {
        emergencyContactName = model.emergencyContactName
        emergencyContactPhone = model.emergencyContactPhone
        doctorNote = model.doctorNote
        hasAcceptedDisclaimer = model.hasAcceptedDisclaimer
        isAppLockEnabled = model.isAppLockEnabled == true
        createdAt = model.createdAt
        updatedAt = model.updatedAt
    }
}
