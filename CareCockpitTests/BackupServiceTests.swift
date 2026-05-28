import XCTest
import SwiftData
@testable import CareCockpit

final class BackupServiceTests: XCTestCase {
    func testEmptyBackupCanEncodeButImportRejectsNoContent() throws {
        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil,
            appBuildVersion: "test",
            deviceName: nil
        )

        let data = try BackupExportService.encode(backup)

        XCTAssertThrowsError(try BackupImportService.decodeBackup(from: data)) { error in
            XCTAssertEqual(error as? BackupImportError, .noImportableContent)
        }
    }

    func testNonEmptyBackupCanEncodeAndDecode() throws {
        let backup = BackupExportService.makeBackup(
            checkIns: [DailyCheckIn(anxietyScore: 6, note: "今日记录")],
            episodes: [AnxietyEpisode(intensity: 8, symptoms: ["心慌"], triggers: ["学习"])],
            medications: [MedicationLog(medicineName: "按医嘱药物", doseText: "按医嘱")],
            frictions: [StudyFrictionLog(subject: "数学", plannedTask: "一小节", frictionTypes: ["任务太大"])],
            settings: AppSettings(hasAcceptedDisclaimer: true),
            safetyPlan: SafetyPlanDTO(emergencyContactName: "家人"),
            reminderSettings: ReminderSettingsDTO(isDailyCheckInEnabled: true),
            appBuildVersion: "test",
            deviceName: nil
        )

        let data = try BackupExportService.encode(backup)
        let decoded = try BackupImportService.decodeBackup(from: data)

        XCTAssertEqual(decoded.totalRecordCount, 4)
        XCTAssertEqual(decoded.dailyCheckIns.first?.note, "今日记录")
        XCTAssertEqual(decoded.anxietyEpisodes.first?.symptoms, ["心慌"])
        XCTAssertEqual(decoded.medicationLogs.first?.doseText, "按医嘱")
        XCTAssertEqual(decoded.studyFrictionLogs.first?.frictionTypes, ["任务太大"])
        XCTAssertEqual(decoded.safetyPlan?.emergencyContactName, "家人")
        XCTAssertEqual(decoded.reminderSettings?.isDailyCheckInEnabled, true)
    }

    func testBackupVersionIsCurrent() {
        let backup = BackupExportService.makeBackup(
            checkIns: [DailyCheckIn()],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil,
            appBuildVersion: "test",
            deviceName: nil
        )

        XCTAssertEqual(backup.backupVersion, 2)
        XCTAssertEqual(backup.effectiveMetadata.backupVersion, 2)
        XCTAssertEqual(backup.effectiveMetadata.schemaVersion, AppConstants.schemaVersion)
        XCTAssertEqual(backup.effectiveMetadata.recordCounts.dailyCheckIns, 1)
    }

    func testInvalidJSONImportFailsWithoutCrash() {
        let invalidData = Data("{ invalid json".utf8)

        XCTAssertThrowsError(try BackupImportService.decodeBackup(from: invalidData)) { error in
            XCTAssertEqual(error as? BackupImportError, .corruptFile)
        }
    }

    func testUnsupportedBackupVersionReturnsClearError() {
        let backup = CareCockpitBackupDTO(
            backupVersion: CareCockpitBackupDTO.currentVersion + 1,
            dailyCheckIns: [DailyCheckInBackupDTO(DailyCheckIn())],
            anxietyEpisodes: [],
            medicationLogs: [],
            studyFrictionLogs: [],
            appSettings: nil
        )

        XCTAssertThrowsError(try BackupImportService.validate(backup)) { error in
            XCTAssertEqual(error as? BackupImportError, .unsupportedVersion(CareCockpitBackupDTO.currentVersion + 1))
        }
    }

    func testInvalidAppNameReturnsClearError() {
        let backup = CareCockpitBackupDTO(
            appName: "Other App",
            dailyCheckIns: [DailyCheckInBackupDTO(DailyCheckIn())],
            anxietyEpisodes: [],
            medicationLogs: [],
            studyFrictionLogs: [],
            appSettings: nil
        )

        XCTAssertThrowsError(try BackupImportService.validate(backup)) { error in
            XCTAssertEqual(error as? BackupImportError, .invalidAppName)
        }
    }

    func testDuplicateRecordIDsReturnClearError() {
        let id = UUID()
        let first = DailyCheckIn(id: id)
        let second = DailyCheckIn(id: id, anxietyScore: 8)
        let backup = CareCockpitBackupDTO(
            dailyCheckIns: [DailyCheckInBackupDTO(first), DailyCheckInBackupDTO(second)],
            anxietyEpisodes: [],
            medicationLogs: [],
            studyFrictionLogs: [],
            appSettings: nil
        )

        XCTAssertThrowsError(try BackupImportService.validate(backup)) { error in
            XCTAssertEqual(error as? BackupImportError, .duplicateRecordIDs)
        }
    }

    func testPreflightReportsCountsSettingsSampleDataAndDuplicates() {
        let existing = DailyCheckIn(date: Date(timeIntervalSince1970: 1_700_000_000), note: "\(SampleDataService.marker) 示例")
        let backup = BackupExportService.makeBackup(
            checkIns: [existing],
            episodes: [],
            medications: [],
            frictions: [],
            settings: AppSettings(hasAcceptedDisclaimer: true),
            appBuildVersion: "test",
            deviceName: nil
        )

        let preflight = BackupImportService.preflight(backup, existingCheckIns: [existing])

        XCTAssertEqual(preflight.recordCounts.dailyCheckIns, 1)
        XCTAssertTrue(preflight.hasSettings)
        XCTAssertTrue(preflight.hasSampleData)
        XCTAssertEqual(preflight.duplicateDailyCheckIns, 1)
        XCTAssertEqual(preflight.totalPotentialDuplicates, 1)
    }

    @MainActor
    func testMergeImportDeduplicatesByStableID() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let existing = DailyCheckIn(id: UUID(), anxietyScore: 6)
        context.insert(existing)
        try context.save()

        let backup = BackupExportService.makeBackup(
            checkIns: [existing],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil,
            appBuildVersion: "test",
            deviceName: nil
        )

        try BackupImportService.apply(
            backup,
            mode: .merge,
            modelContext: context,
            existingCheckIns: [existing],
            existingEpisodes: [],
            existingMedications: [],
            existingFrictions: [],
            existingSettings: [],
            allowAppLock: false
        )

        let records = try context.fetch(FetchDescriptor<DailyCheckIn>())
        XCTAssertEqual(records.count, 1)
    }

    @MainActor
    func testReplaceImportValidationFailureDoesNotDeleteExistingData() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let existing = DailyCheckIn(anxietyScore: 6)
        context.insert(existing)
        try context.save()

        let invalidBackup = CareCockpitBackupDTO(
            appName: "Other App",
            dailyCheckIns: [DailyCheckInBackupDTO(DailyCheckIn(anxietyScore: 8))],
            anxietyEpisodes: [],
            medicationLogs: [],
            studyFrictionLogs: [],
            appSettings: nil
        )

        XCTAssertThrowsError(try BackupImportService.apply(
            invalidBackup,
            mode: .replace,
            modelContext: context,
            existingCheckIns: [existing],
            existingEpisodes: [],
            existingMedications: [],
            existingFrictions: [],
            existingSettings: [],
            allowAppLock: false
        ))

        let records = try context.fetch(FetchDescriptor<DailyCheckIn>())
        XCTAssertEqual(records.count, 1)
        XCTAssertEqual(records.first?.id, existing.id)
    }

    @MainActor
    private func makeContainer() throws -> ModelContainer {
        let schema = Schema([
            DailyCheckIn.self,
            AnxietyEpisode.self,
            MedicationLog.self,
            StudyFrictionLog.self,
            AppSettings.self
        ])
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: true)
        return try ModelContainer(for: schema, configurations: [configuration])
    }
}
