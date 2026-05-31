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

        XCTAssertEqual(backup.backupVersion, AppConstants.backupVersion)
        XCTAssertEqual(backup.effectiveMetadata.backupVersion, AppConstants.backupVersion)
        XCTAssertEqual(backup.effectiveMetadata.schemaVersion, AppConstants.schemaVersion)
        XCTAssertEqual(backup.effectiveMetadata.recordCounts.dailyCheckIns, 1)
    }

    func testBackupDTOSupportsSleepSessions() throws {
        let session = SleepSession(
            startTime: Date(timeIntervalSince1970: 1_700_000_000),
            endTime: Date(timeIntervalSince1970: 1_700_003_600),
            sleepType: "午睡"
        )
        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            sleepSessions: [session],
            settings: nil,
            appBuildVersion: "test",
            deviceName: nil
        )

        let decoded = try BackupImportService.decodeBackup(from: BackupExportService.encode(backup))

        XCTAssertEqual(decoded.sleepSessions.count, 1)
        XCTAssertEqual(decoded.totalRecordCount, 1)
        XCTAssertEqual(decoded.effectiveMetadata.recordCounts.sleepSessions, 1)
    }

    func testOldBackupWithoutSleepSessionsImportsAsEmptyArray() throws {
        let json = """
        {
          "appName": "Care Cockpit",
          "backupVersion": 2,
          "exportedAt": "2023-11-14T22:13:20Z",
          "schemaVersion": 1,
          "recordCounts": {
            "dailyCheckIns": 1,
            "anxietyEpisodes": 0,
            "medicationLogs": 0,
            "studyFrictionLogs": 0
          },
          "dailyCheckIns": [{
            "id": "11111111-1111-1111-1111-111111111111",
            "date": "2023-11-14T22:13:20Z",
            "moodScore": 5,
            "anxietyScore": 5,
            "energyScore": 5,
            "sleepHours": 7,
            "sleepQuality": 5,
            "startupDifficulty": 5,
            "note": "旧备份",
            "createdAt": "2023-11-14T22:13:20Z"
          }],
          "anxietyEpisodes": [],
          "medicationLogs": [],
          "studyFrictionLogs": []
        }
        """

        let decoded = try BackupImportService.decodeBackup(from: Data(json.utf8))

        XCTAssertEqual(decoded.dailyCheckIns.count, 1)
        XCTAssertEqual(decoded.sleepSessions.count, 0)
        XCTAssertEqual(decoded.effectiveMetadata.recordCounts.sleepSessions, 0)
    }

    func testBackupDTOSupportsMedicationItemsWithDoseHistory() throws {
        let item = MedicationItem(name: "劳拉西泮", currentDose: "0.5片")
        item.doseChanges = [
            DoseChange(dose: "1片", changedAt: Date(timeIntervalSince1970: 1_700_000_000), item: item),
            DoseChange(dose: "0.5片", changedAt: Date(timeIntervalSince1970: 1_700_086_400), item: item)
        ]
        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            medicationItems: [item],
            settings: nil,
            appBuildVersion: "test",
            deviceName: nil
        )

        let decoded = try BackupImportService.decodeBackup(from: BackupExportService.encode(backup))

        XCTAssertEqual(decoded.medicationItems.count, 1)
        XCTAssertEqual(decoded.totalRecordCount, 1)
        XCTAssertEqual(decoded.effectiveMetadata.recordCounts.medicationItems, 1)
        XCTAssertEqual(decoded.medicationItems.first?.name, "劳拉西泮")
        XCTAssertEqual(decoded.medicationItems.first?.currentDose, "0.5片")
        // dose 历史按时间升序保留。
        XCTAssertEqual(decoded.medicationItems.first?.doseChanges.map(\.dose), ["1片", "0.5片"])
    }

    func testOldBackupWithoutMedicationItemsImportsAsEmptyArray() throws {
        let json = """
        {
          "appName": "Care Cockpit",
          "backupVersion": 3,
          "exportedAt": "2023-11-14T22:13:20Z",
          "schemaVersion": 2,
          "dailyCheckIns": [{
            "id": "22222222-2222-2222-2222-222222222222",
            "date": "2023-11-14T22:13:20Z",
            "moodScore": 5,
            "anxietyScore": 5,
            "energyScore": 5,
            "sleepHours": 7,
            "sleepQuality": 5,
            "startupDifficulty": 5,
            "note": "无药房菜单的旧备份",
            "createdAt": "2023-11-14T22:13:20Z"
          }],
          "anxietyEpisodes": [],
          "medicationLogs": [],
          "studyFrictionLogs": []
        }
        """

        let decoded = try BackupImportService.decodeBackup(from: Data(json.utf8))

        XCTAssertEqual(decoded.dailyCheckIns.count, 1)
        XCTAssertEqual(decoded.medicationItems.count, 0)
        XCTAssertEqual(decoded.effectiveMetadata.recordCounts.medicationItems, 0)
    }

    @MainActor
    func testMedicationItemImportRestoresDoseHistory() throws {
        let container = try makeContainer()
        let context = container.mainContext

        let item = MedicationItem(name: "舍曲林", currentDose: "1片")
        item.doseChanges = [
            DoseChange(dose: "2片", changedAt: Date(timeIntervalSince1970: 1_700_000_000), item: item),
            DoseChange(dose: "1片", changedAt: Date(timeIntervalSince1970: 1_700_086_400), item: item)
        ]
        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            medicationItems: [item],
            settings: nil,
            appBuildVersion: "test",
            deviceName: nil
        )
        let decoded = try BackupImportService.decodeBackup(from: BackupExportService.encode(backup))

        try BackupImportService.apply(
            decoded,
            mode: .replace,
            modelContext: context,
            existingCheckIns: [],
            existingEpisodes: [],
            existingMedications: [],
            existingFrictions: [],
            existingMedicationItems: [],
            existingSettings: [],
            allowAppLock: false
        )

        let restored = try context.fetch(FetchDescriptor<MedicationItem>())
        XCTAssertEqual(restored.count, 1)
        XCTAssertEqual(restored.first?.currentDose, "1片")
        XCTAssertEqual(restored.first?.sortedDoseHistory.map(\.dose), ["2片", "1片"])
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
            sleepSessions: [SleepSession(startTime: existing.date, endTime: existing.date.addingTimeInterval(3_600), note: "\(SampleDataService.marker) 示例")],
            settings: AppSettings(hasAcceptedDisclaimer: true),
            appBuildVersion: "test",
            deviceName: nil
        )

        let preflight = BackupImportService.preflight(backup, existingCheckIns: [existing])

        XCTAssertEqual(preflight.recordCounts.dailyCheckIns, 1)
        XCTAssertEqual(preflight.recordCounts.sleepSessions, 1)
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
            MedicationItem.self,
            DoseChange.self,
            StudyFrictionLog.self,
            SleepSession.self,
            AppSettings.self
        ])
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: true)
        return try ModelContainer(for: schema, configurations: [configuration])
    }
}
