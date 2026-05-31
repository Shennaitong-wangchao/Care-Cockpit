import Foundation
import UIKit

enum BackupExportService {
    static func makeBackup(
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession] = [],
        medicationItems: [MedicationItem] = [],
        settings: AppSettings?,
        safetyPlan: SafetyPlanDTO? = nil,
        reminderSettings: ReminderSettingsDTO? = nil,
        safetyCards: [SafetyCard] = [],
        emergencyInfoCards: [EmergencyInfoCard] = [],
        exportProfiles: [ExportProfile] = [],
        exportedAt: Date = Date(),
        appBuildVersion: String? = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String,
        deviceName: String? = UIDevice.current.name
    ) -> CareCockpitBackupDTO {
        CareCockpitBackupDTO(
            exportedAt: exportedAt,
            appBuildVersion: appBuildVersion,
            schemaVersion: AppConstants.schemaVersion,
            deviceName: deviceName,
            dailyCheckIns: checkIns.map(DailyCheckInBackupDTO.init),
            anxietyEpisodes: episodes.map(AnxietyEpisodeBackupDTO.init),
            medicationLogs: medications.map(MedicationLogBackupDTO.init),
            studyFrictionLogs: frictions.map(StudyFrictionLogBackupDTO.init),
            sleepSessions: sleepSessions.map(SleepSessionBackupDTO.init),
            medicationItems: medicationItems.map(MedicationItemBackupDTO.init),
            appSettings: settings.map(AppSettingsBackupDTO.init),
            safetyPlan: safetyPlan,
            reminderSettings: reminderSettings,
            safetyCards: safetyCards.map(SafetyCardBackupDTO.init),
            emergencyInfoCards: emergencyInfoCards.map(EmergencyInfoCardBackupDTO.init),
            exportProfiles: exportProfiles.map(ExportProfileBackupDTO.init)
        )
    }

    static func encode(_ backup: CareCockpitBackupDTO) throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        encoder.dateEncodingStrategy = .iso8601
        return try encoder.encode(backup)
    }

    static func exportText(_ backup: CareCockpitBackupDTO) throws -> String {
        let data = try encode(backup)
        return String(decoding: data, as: UTF8.self)
    }

    static func writeBackupFile(_ backup: CareCockpitBackupDTO, now: Date = Date()) throws -> URL {
        let data = try encode(backup)
        let fileURL = FileManager.default.temporaryDirectory
            .appendingPathComponent(fileName(for: now), conformingTo: .json)
        try data.write(to: fileURL, options: [.atomic])
        return fileURL
    }

    static func fileName(for date: Date) -> String {
        "CareCockpit_Backup_\(FileDateFormatter.fileStamp(from: date)).json"
    }
}
