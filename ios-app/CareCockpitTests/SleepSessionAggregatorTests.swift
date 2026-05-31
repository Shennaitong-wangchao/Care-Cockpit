import XCTest
@testable import CareCockpit

final class SleepSessionAggregatorTests: XCTestCase {
    private let calendar = Calendar(identifier: .gregorian)
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    func testAttributionUsesWakeTime() {
        let day = calendar.startOfDay(for: now)
        let previousDay = calendar.date(byAdding: .day, value: -1, to: day)!
        let session = SleepSession(
            startTime: previousDay.addingTimeInterval(23 * 3_600),
            endTime: day.addingTimeInterval(7 * 3_600)
        )

        let attributed = SleepSessionAggregator.attributionDate(for: session, calendar: calendar)
        XCTAssertTrue(calendar.isDate(attributed, inSameDayAs: day))
    }

    func testAttributionFallsBackToStartTimeWhenNoEndTime() {
        let day = calendar.startOfDay(for: now)
        let session = SleepSession(startTime: day.addingTimeInterval(13 * 3_600), endTime: nil)

        let attributed = SleepSessionAggregator.attributionDate(for: session, calendar: calendar)
        XCTAssertTrue(calendar.isDate(attributed, inSameDayAs: day))
    }

    func testSessionsOnDayPicksByWakeTime() {
        let day = calendar.startOfDay(for: now)
        let previousDay = calendar.date(byAdding: .day, value: -1, to: day)!
        let crossMidnight = SleepSession(
            startTime: previousDay.addingTimeInterval(23 * 3_600),
            endTime: day.addingTimeInterval(7 * 3_600)
        )
        let earlierNap = SleepSession(
            startTime: previousDay.addingTimeInterval(14 * 3_600),
            endTime: previousDay.addingTimeInterval(15 * 3_600)
        )

        let today = SleepSessionAggregator.sessions(on: day, from: [crossMidnight, earlierNap], calendar: calendar)
        XCTAssertEqual(today.count, 1)
        XCTAssertEqual(today.first?.id, crossMidnight.id)
    }

    func testTotalAndDaytimeMinutes() {
        let day = calendar.startOfDay(for: now)
        let night = SleepSession(
            startTime: day.addingTimeInterval(22 * 3_600),
            endTime: day.addingTimeInterval(24 * 3_600),
            sleepType: "夜间睡眠"
        )
        let nap = SleepSession(
            startTime: day.addingTimeInterval(13 * 3_600),
            endTime: day.addingTimeInterval(13 * 3_600 + 40 * 60),
            sleepType: "午睡"
        )

        XCTAssertEqual(SleepSessionAggregator.totalMinutes([night, nap]), 160)
        XCTAssertEqual(SleepSessionAggregator.daytimeMinutes([night, nap]), 40)
    }

    func testLatestPicksByWakeTime() {
        let day = calendar.startOfDay(for: now)
        let earlier = SleepSession(
            startTime: day.addingTimeInterval(13 * 3_600),
            endTime: day.addingTimeInterval(14 * 3_600)
        )
        let later = SleepSession(
            startTime: day.addingTimeInterval(20 * 3_600),
            endTime: day.addingTimeInterval(21 * 3_600)
        )

        XCTAssertEqual(SleepSessionAggregator.latest([earlier, later])?.id, later.id)
    }

    func testDurationIsDerivedFromEndTimeNotStoredField() {
        let day = calendar.startOfDay(for: now)
        let session = SleepSession(
            startTime: day.addingTimeInterval(1 * 3_600),
            endTime: day.addingTimeInterval(3 * 3_600),
            durationMinutes: 999 // 故意传错的存储值，应被忽略
        )

        XCTAssertNil(session.durationMinutes)
        XCTAssertEqual(session.effectiveDurationMinutes, 120)
    }

    func testDurationStoredOnlyWhenNoEndTime() {
        let session = SleepSession(startTime: now, endTime: nil, durationMinutes: 45)
        XCTAssertEqual(session.durationMinutes, 45)
        XCTAssertEqual(session.effectiveDurationMinutes, 45)
    }
}
