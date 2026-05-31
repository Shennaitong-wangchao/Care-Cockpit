import XCTest
@testable import CareCockpit

final class SleepSessionTests: XCTestCase {
    func testSleepSessionValidatorAcceptsValidData() {
        let start = Date()
        let end = start.addingTimeInterval(90 * 60)

        let messages = SleepSessionValidator.validate(
            startTime: start,
            endTime: end,
            durationMinutes: 90,
            sleepQuality: 7,
            wakeEnergy: 6,
            wakeMood: 6,
            note: "午睡后清醒"
        )

        XCTAssertFalse(messages.hasErrors)
    }

    func testSleepSessionValidatorRejectsEndBeforeStart() {
        let start = Date()
        let end = start.addingTimeInterval(-60)

        let messages = SleepSessionValidator.validate(
            startTime: start,
            endTime: end,
            durationMinutes: nil,
            sleepQuality: 5,
            wakeEnergy: 5,
            wakeMood: 5,
            note: ""
        )

        XCTAssertTrue(messages.hasErrors)
        XCTAssertTrue(messages.contains { $0.text.contains("结束时间不能比开始时间早") })
    }

    func testSleepSessionDTOEncodeDecode() throws {
        let session = SleepSession(
            startTime: Date(timeIntervalSince1970: 1_700_000_000),
            endTime: Date(timeIntervalSince1970: 1_700_007_200),
            sleepType: "药后睡眠",
            sleepQuality: 6,
            wakeEnergy: 4,
            wakeMood: 5,
            preSleepState: ["药后困"],
            afterWakeState: ["仍然困"],
            relatedMedication: true,
            note: "记录事实"
        )

        let dto = SleepSessionBackupDTO(session)
        let data = try JSONEncoder().encode(dto)
        let decoded = try JSONDecoder().decode(SleepSessionBackupDTO.self, from: data)

        XCTAssertEqual(decoded.sleepType, "药后睡眠")
        XCTAssertEqual(decoded.durationMinutes, 120)
        XCTAssertEqual(decoded.preSleepState, ["药后困"])
        XCTAssertTrue(decoded.relatedMedication)
    }
}
