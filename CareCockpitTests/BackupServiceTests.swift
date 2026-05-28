import XCTest
@testable import CareCockpit

final class BackupServiceTests: XCTestCase {
    func testEmptyBackupCanEncodeAndDecode() throws {
        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil
        )

        let data = try BackupExportService.encode(backup)
        let decoded = try BackupImportService.decodeBackup(from: data)

        XCTAssertEqual(decoded.appName, "Care Cockpit")
        XCTAssertEqual(decoded.backupVersion, CareCockpitBackupDTO.currentVersion)
        XCTAssertEqual(decoded.totalRecordCount, 0)
    }

    func testNonEmptyBackupCanEncodeAndDecode() throws {
        let backup = BackupExportService.makeBackup(
            checkIns: [DailyCheckIn(anxietyScore: 6, note: "今日记录")],
            episodes: [AnxietyEpisode(intensity: 8, symptoms: ["心慌"], triggers: ["学习"])],
            medications: [MedicationLog(medicineName: "按医嘱药物", doseText: "按医嘱")],
            frictions: [StudyFrictionLog(subject: "数学", plannedTask: "一小节", frictionTypes: ["任务太大"])],
            settings: AppSettings(hasAcceptedDisclaimer: true)
        )

        let data = try BackupExportService.encode(backup)
        let decoded = try BackupImportService.decodeBackup(from: data)

        XCTAssertEqual(decoded.totalRecordCount, 4)
        XCTAssertEqual(decoded.dailyCheckIns.first?.note, "今日记录")
        XCTAssertEqual(decoded.anxietyEpisodes.first?.symptoms, ["心慌"])
        XCTAssertEqual(decoded.medicationLogs.first?.doseText, "按医嘱")
        XCTAssertEqual(decoded.studyFrictionLogs.first?.frictionTypes, ["任务太大"])
    }

    func testBackupVersionIsCurrent() {
        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil
        )

        XCTAssertEqual(backup.backupVersion, 1)
    }

    func testInvalidJSONImportFailsWithoutCrash() {
        let invalidData = Data("{ invalid json".utf8)

        XCTAssertThrowsError(try BackupImportService.decodeBackup(from: invalidData))
    }
}
