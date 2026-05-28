import Foundation

struct CareCockpitBackupDTO: Codable {
    static let currentVersion = 1

    var appName: String
    var backupVersion: Int
    var exportedAt: Date
    var dailyCheckIns: [DailyCheckInBackupDTO]
    var anxietyEpisodes: [AnxietyEpisodeBackupDTO]
    var medicationLogs: [MedicationLogBackupDTO]
    var studyFrictionLogs: [StudyFrictionLogBackupDTO]
    var appSettings: AppSettingsBackupDTO?

    init(
        appName: String = "Care Cockpit",
        backupVersion: Int = CareCockpitBackupDTO.currentVersion,
        exportedAt: Date = Date(),
        dailyCheckIns: [DailyCheckInBackupDTO],
        anxietyEpisodes: [AnxietyEpisodeBackupDTO],
        medicationLogs: [MedicationLogBackupDTO],
        studyFrictionLogs: [StudyFrictionLogBackupDTO],
        appSettings: AppSettingsBackupDTO?
    ) {
        self.appName = appName
        self.backupVersion = backupVersion
        self.exportedAt = exportedAt
        self.dailyCheckIns = dailyCheckIns
        self.anxietyEpisodes = anxietyEpisodes
        self.medicationLogs = medicationLogs
        self.studyFrictionLogs = studyFrictionLogs
        self.appSettings = appSettings
    }

    var totalRecordCount: Int {
        dailyCheckIns.count + anxietyEpisodes.count + medicationLogs.count + studyFrictionLogs.count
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

