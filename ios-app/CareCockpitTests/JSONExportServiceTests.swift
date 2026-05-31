import XCTest
@testable import CareCockpit

final class JSONExportServiceTests: XCTestCase {
    func testExportNonEmptyJSON() throws {
        let json = JSONExportService.export(
            checkIns: [DailyCheckIn(anxietyScore: 6)],
            episodes: [AnxietyEpisode(intensity: 7, symptoms: ["心慌"])],
            medications: [MedicationLog(medicineName: "按医嘱药物", doseText: "按医嘱")],
            frictions: [StudyFrictionLog(subject: "数学", plannedTask: "只做一道题")],
            sleepSessions: [SleepSession(sleepType: "午睡")],
            settings: AppSettings(hasAcceptedDisclaimer: true)
        )

        XCTAssertFalse(json.isEmpty)

        let data = try XCTUnwrap(json.data(using: .utf8))
        let object = try JSONSerialization.jsonObject(with: data)
        let dictionary = try XCTUnwrap(object as? [String: Any])

        XCTAssertEqual(dictionary["appName"] as? String, "Care Cockpit")
        XCTAssertNotNil(dictionary["dailyCheckIns"])
        XCTAssertNotNil(dictionary["anxietyEpisodes"])
        XCTAssertNotNil(dictionary["medicationLogs"])
        XCTAssertNotNil(dictionary["studyFrictionLogs"])
        XCTAssertNotNil(dictionary["sleepSessions"])
    }

    func testExportEmptyDataDoesNotCrash() throws {
        let json = JSONExportService.export(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil
        )

        let data = try XCTUnwrap(json.data(using: .utf8))
        let object = try JSONSerialization.jsonObject(with: data)
        XCTAssertNotNil(object)
    }
}
