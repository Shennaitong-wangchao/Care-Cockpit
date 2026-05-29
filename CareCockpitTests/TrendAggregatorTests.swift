import XCTest
@testable import CareCockpit

final class TrendAggregatorTests: XCTestCase {
    private let calendar = Calendar(identifier: .gregorian)
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    func testEmptyDataDoesNotCrash() {
        let summary = TrendAggregator.aggregate(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            range: .last7,
            now: now,
            calendar: calendar
        )

        XCTAssertEqual(summary.dailyScores.count, 7)
        XCTAssertTrue(summary.dailyScores.allSatisfy { $0.anxietyScore == nil })
        XCTAssertTrue(summary.episodes.allSatisfy { $0.count == 0 })
        XCTAssertTrue(summary.medications.allSatisfy { $0.count == 0 })
    }

    func testDailyCheckInAggregatesByDayUsingLatestUpdate() {
        let day = calendar.startOfDay(for: now)
        let older = DailyCheckIn(
            date: day.addingTimeInterval(8 * 3_600),
            anxietyScore: 3,
            energyScore: 6,
            startupDifficulty: 4,
            updatedAt: day.addingTimeInterval(9 * 3_600)
        )
        let newer = DailyCheckIn(
            date: day.addingTimeInterval(10 * 3_600),
            anxietyScore: 8,
            energyScore: 2,
            startupDifficulty: 7,
            updatedAt: day.addingTimeInterval(11 * 3_600)
        )

        let summary = TrendAggregator.aggregate(
            checkIns: [older, newer],
            episodes: [],
            medications: [],
            frictions: [],
            range: .last7,
            now: now,
            calendar: calendar
        )

        let point = summary.dailyScores.first { calendar.isDate($0.date, inSameDayAs: day) }
        XCTAssertEqual(point?.anxietyScore, 8)
        XCTAssertEqual(point?.energyScore, 2)
        XCTAssertEqual(point?.startupDifficulty, 7)
    }

    func testAnxietyEpisodeCountAggregatesByDay() {
        let day = calendar.startOfDay(for: now)
        let episodes = [
            AnxietyEpisode(startTime: day.addingTimeInterval(10 * 3_600), intensity: 4),
            AnxietyEpisode(startTime: day.addingTimeInterval(12 * 3_600), intensity: 9)
        ]

        let summary = TrendAggregator.aggregate(
            checkIns: [],
            episodes: episodes,
            medications: [],
            frictions: [],
            range: .last7,
            now: now,
            calendar: calendar
        )

        let point = summary.episodes.first { calendar.isDate($0.date, inSameDayAs: day) }
        XCTAssertEqual(point?.count, 2)
        XCTAssertEqual(point?.maxIntensity, 9)
    }

    func testSleepTrendAggregatesDailyTotalSleepHours() {
        let day = calendar.startOfDay(for: now)
        let sessions = [
            SleepSession(startTime: day.addingTimeInterval(1 * 3_600), endTime: day.addingTimeInterval(3 * 3_600)),
            SleepSession(startTime: day.addingTimeInterval(22 * 3_600), endTime: day.addingTimeInterval(24 * 3_600))
        ]

        let summary = TrendAggregator.aggregate(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            sleepSessions: sessions,
            range: .last7,
            now: now,
            calendar: calendar
        )

        let point = summary.sleep.first { calendar.isDate($0.date, inSameDayAs: day) }
        XCTAssertEqual(point?.totalSleepHours, 4)
        XCTAssertEqual(point?.sessionCount, 2)
    }

    func testSleepTrendAggregatesDaytimeSleepHours() {
        let day = calendar.startOfDay(for: now)
        let sessions = [
            SleepSession(startTime: day.addingTimeInterval(13 * 3_600), endTime: day.addingTimeInterval(14 * 3_600), sleepType: "午睡"),
            SleepSession(startTime: day.addingTimeInterval(23 * 3_600), endTime: day.addingTimeInterval(24 * 3_600), sleepType: "夜间睡眠")
        ]

        let summary = TrendAggregator.aggregate(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            sleepSessions: sessions,
            range: .last7,
            now: now,
            calendar: calendar
        )

        let point = summary.sleep.first { calendar.isDate($0.date, inSameDayAs: day) }
        XCTAssertEqual(point?.daytimeSleepHours, 1)
    }

    func testDailySleepFallsBackToDailyCheckInWhenNoSleepSession() {
        let day = calendar.startOfDay(for: now)
        let summary = TrendAggregator.aggregate(
            checkIns: [DailyCheckIn(date: day, sleepHours: 6.5)],
            episodes: [],
            medications: [],
            frictions: [],
            range: .last7,
            now: now,
            calendar: calendar
        )

        let point = summary.dailyScores.first { calendar.isDate($0.date, inSameDayAs: day) }
        XCTAssertEqual(point?.sleepHours, 6.5)
    }

    func testCrossMidnightSleepIsAttributedToWakeDay() {
        let day = calendar.startOfDay(for: now)
        let previousDay = calendar.date(byAdding: .day, value: -1, to: day)!
        // 昨夜 23:00 入睡、今早 07:00 醒来，应归入「今天」。
        let session = SleepSession(
            startTime: previousDay.addingTimeInterval(23 * 3_600),
            endTime: day.addingTimeInterval(7 * 3_600)
        )

        let summary = TrendAggregator.aggregate(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            sleepSessions: [session],
            range: .last7,
            now: now,
            calendar: calendar
        )

        let today = summary.sleep.first { calendar.isDate($0.date, inSameDayAs: day) }
        let yesterday = summary.sleep.first { calendar.isDate($0.date, inSameDayAs: previousDay) }
        XCTAssertEqual(today?.totalSleepHours, 8)
        XCTAssertEqual(today?.sessionCount, 1)
        XCTAssertEqual(yesterday?.totalSleepHours, 0)
        XCTAssertEqual(yesterday?.sessionCount, 0)
    }

    func testTopThreeCountsAndSorts() {
        let result = TrendAggregator.topThree(["任务太大", "身体困", "任务太大", "手机分心", "身体困", "任务太大", ""])

        XCTAssertEqual(result.count, 3)
        XCTAssertEqual(result[0].0, "任务太大")
        XCTAssertEqual(result[0].1, 3)
        XCTAssertEqual(result[1].0, "身体困")
        XCTAssertEqual(result[1].1, 2)
    }
}
