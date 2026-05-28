import Foundation

enum JSONExportService {
    static func export(
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        frictions: [StudyFrictionLog],
        settings: AppSettings?
    ) -> String {
        let payload = ExportPayload(
            exportedAt: Date(),
            appName: AppConstants.appName,
            privacyNote: AppConstants.privacyNote,
            dailyCheckIns: checkIns.map(DailyCheckInDTO.init),
            anxietyEpisodes: episodes.map(AnxietyEpisodeDTO.init),
            medicationLogs: medications.map(MedicationLogDTO.init),
            studyFrictionLogs: frictions.map(StudyFrictionLogDTO.init),
            settings: settings.map(AppSettingsDTO.init)
        )

        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        encoder.dateEncodingStrategy = .iso8601

        guard
            let data = try? encoder.encode(payload),
            let string = String(data: data, encoding: .utf8)
        else {
            return "{}"
        }
        return string
    }
}

private struct ExportPayload: Codable {
    let exportedAt: Date
    let appName: String
    let privacyNote: String
    let dailyCheckIns: [DailyCheckInDTO]
    let anxietyEpisodes: [AnxietyEpisodeDTO]
    let medicationLogs: [MedicationLogDTO]
    let studyFrictionLogs: [StudyFrictionLogDTO]
    let settings: AppSettingsDTO?
}

private struct DailyCheckInDTO: Codable {
    let id: UUID
    let date: Date
    let moodScore: Int
    let anxietyScore: Int
    let energyScore: Int
    let sleepHours: Double
    let sleepQuality: Int
    let bodyStatus: String?
    let startupDifficulty: Int
    let note: String
    let createdAt: Date
    let updatedAt: Date?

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

private struct AnxietyEpisodeDTO: Codable {
    let id: UUID
    let startTime: Date
    let endTime: Date?
    let intensity: Int
    let symptoms: [String]
    let triggers: [String]
    let copingActions: [String]
    let medicationTaken: Bool
    let note: String
    let createdAt: Date
    let updatedAt: Date?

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

private struct MedicationLogDTO: Codable {
    let id: UUID
    let time: Date
    let medicineName: String
    let doseText: String
    let reason: String
    let effectOnsetMinutes: Int?
    let sedationLevel: Int
    let sedationDurationHours: Double?
    let sideEffects: [String]
    let note: String
    let createdAt: Date
    let updatedAt: Date?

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

private struct StudyFrictionLogDTO: Codable {
    let id: UUID
    let time: Date
    let subject: String?
    let plannedTask: String
    let frictionTypes: [String]
    let minimumNextStep: String
    let completedMinimumStep: Bool
    let note: String
    let createdAt: Date
    let updatedAt: Date?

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

private struct AppSettingsDTO: Codable {
    let emergencyContactName: String?
    let emergencyContactPhone: String?
    let doctorNote: String?
    let hasAcceptedDisclaimer: Bool
    let isAppLockEnabled: Bool
    let createdAt: Date
    let updatedAt: Date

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
