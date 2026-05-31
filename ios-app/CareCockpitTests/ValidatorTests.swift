import XCTest
@testable import CareCockpit

final class ValidatorTests: XCTestCase {
    func testMedicationLogEmptyNameAndDoseReturnErrors() {
        let messages = MedicationLogValidator.validate(
            medicineName: " ",
            doseText: "",
            sedationLevel: 5,
            sedationDurationHoursText: ""
        )

        XCTAssertTrue(messages.hasErrors)
        XCTAssertTrue(messages.contains { $0.text.contains("药名") })
        XCTAssertTrue(messages.contains { $0.text.contains("剂量") })
    }

    func testDailyCheckInSleepHoursOutOfRangeReturnsError() {
        let messages = DailyCheckInValidator.validate(
            moodScore: 5,
            anxietyScore: 5,
            energyScore: 5,
            sleepHours: 25,
            sleepQuality: 5,
            startupDifficulty: 5,
            note: ""
        )

        XCTAssertTrue(messages.hasErrors)
        XCTAssertTrue(messages.contains { $0.text.contains("睡眠时长") })
    }

    func testAnxietyEpisodeEndBeforeStartReturnsError() {
        let start = Date()
        let messages = AnxietyEpisodeValidator.validate(
            startTime: start,
            endTime: start.addingTimeInterval(-60),
            intensity: 5,
            symptoms: ["心慌"],
            triggers: [],
            copingActions: []
        )

        XCTAssertTrue(messages.hasErrors)
        XCTAssertTrue(messages.contains { $0.text.contains("结束时间") })
    }

    func testStudyFrictionEmptyPlannedTaskReturnsError() {
        let messages = StudyFrictionValidator.validate(
            plannedTask: "",
            minimumNextStep: "只打开书"
        )

        XCTAssertTrue(messages.hasErrors)
        XCTAssertTrue(messages.contains { $0.text.contains("原计划") })
    }
}
