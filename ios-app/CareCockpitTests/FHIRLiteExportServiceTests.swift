import XCTest
@testable import CareCockpit

// C6 FHIR-lite 导出测试：Bundle 结构有效性、Observation 映射正确、非正式交换标注、不含发作/用药资源。
final class FHIRLiteExportServiceTests: XCTestCase {

    private func parse(_ json: String) throws -> [String: Any] {
        let data = Data(json.utf8)
        return try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
    }

    // 输出是合法 Bundle(type=collection)，带非正式交换标注。
    func testProducesValidCollectionBundleWithInformalTag() throws {
        let checkIn = DailyCheckIn(moodScore: 6, anxietyScore: 3, energyScore: 5)
        let json = FHIRLiteExportService.export(checkIns: [checkIn], sleepSessions: [])
        let bundle = try parse(json)

        XCTAssertEqual(bundle["resourceType"] as? String, "Bundle")
        XCTAssertEqual(bundle["type"] as? String, "collection")

        let meta = try XCTUnwrap(bundle["meta"] as? [String: Any])
        let tags = try XCTUnwrap(meta["tag"] as? [[String: Any]])
        XCTAssertEqual(tags.first?["code"] as? String, "informal-export")
    }

    // 每个打卡映射出 3 个 Observation（mood/anxiety/energy），值与单位正确。
    func testCheckInMapsToThreeObservations() throws {
        let checkIn = DailyCheckIn(moodScore: 6, anxietyScore: 3, energyScore: 5)
        let json = FHIRLiteExportService.export(checkIns: [checkIn], sleepSessions: [])
        let bundle = try parse(json)
        let entries = try XCTUnwrap(bundle["entry"] as? [[String: Any]])

        XCTAssertEqual(entries.count, 3)
        let codes = entries.compactMap { entry -> String? in
            let resource = entry["resource"] as? [String: Any]
            let code = resource?["code"] as? [String: Any]
            let coding = (code?["coding"] as? [[String: Any]])?.first
            return coding?["code"] as? String
        }
        XCTAssertEqual(Set(codes), ["mood-score", "anxiety-score", "energy-score"])

        // 每个 Observation 都是 status=final 且带 valueQuantity。
        for entry in entries {
            let resource = try XCTUnwrap(entry["resource"] as? [String: Any])
            XCTAssertEqual(resource["resourceType"] as? String, "Observation")
            XCTAssertEqual(resource["status"] as? String, "final")
            XCTAssertNotNil(resource["valueQuantity"] as? [String: Any])
        }
    }

    // 睡眠时长映射为小时单位的 Observation。
    func testSleepMapsToHoursObservation() throws {
        let start = Date()
        let sleep = SleepSession(startTime: start, endTime: start.addingTimeInterval(3600 * 7.5))
        let json = FHIRLiteExportService.export(checkIns: [], sleepSessions: [sleep])
        let bundle = try parse(json)
        let entries = try XCTUnwrap(bundle["entry"] as? [[String: Any]])

        XCTAssertEqual(entries.count, 1)
        let resource = try XCTUnwrap(entries.first?["resource"] as? [String: Any])
        let valueQuantity = try XCTUnwrap(resource["valueQuantity"] as? [String: Any])
        XCTAssertEqual(valueQuantity["unit"] as? String, "h")
        XCTAssertEqual(valueQuantity["value"] as? Double, 7.5)
    }

    // 无 endTime 且无 durationMinutes 的睡眠不产出资源（无可量化值）。
    func testSleepWithoutDurationSkipped() throws {
        let sleep = SleepSession(startTime: Date(), endTime: nil, durationMinutes: nil)
        let json = FHIRLiteExportService.export(checkIns: [], sleepSessions: [sleep])
        let bundle = try parse(json)
        let entries = try XCTUnwrap(bundle["entry"] as? [[String: Any]])
        XCTAssertTrue(entries.isEmpty)
    }
}
