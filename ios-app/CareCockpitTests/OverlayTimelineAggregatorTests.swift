import XCTest
@testable import CareCockpit

// OverlayTimelineAggregator 测试（B1）：归日口径、空判定、窗内逐日聚合、睡眠轴上限。
// 用固定 now + UTC 时区构造确定性输入，与 InsightEngine 测试同风格。
final class OverlayTimelineAggregatorTests: XCTestCase {
    private let zone = TimeZone(identifier: "UTC")!
    private var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = zone
        return c
    }
    // 锚定「现在」：2026-04-15 12:00 UTC。
    private var now: Date {
        var c = DateComponents()
        c.year = 2026; c.month = 4; c.day = 15; c.hour = 12
        return calendar.date(from: c)!
    }

    private func dayDate(offset: Int, hour: Int = 12) -> Date {
        let base = calendar.startOfDay(for: now)
        let shifted = calendar.date(byAdding: .day, value: offset, to: base)!
        return calendar.date(byAdding: .hour, value: hour, to: shifted)!
    }

    private func sleep(offset: Int, minutes: Int) -> SleepSession {
        let start = dayDate(offset: offset, hour: 1)
        let end = calendar.date(byAdding: .minute, value: minutes, to: start)!
        return SleepSession(startTime: start, endTime: end)
    }

    // 空数据 → isEmpty，且窗长 = range.days。
    func testEmptyWhenNoRecords() {
        let timeline = OverlayTimelineAggregator.build(
            checkIns: [], episodes: [], medications: [], sleepSessions: [],
            range: .last7, now: now, calendar: calendar
        )
        XCTAssertTrue(timeline.isEmpty)
        XCTAssertEqual(timeline.days.count, 7)
    }

    // 各类记录归到正确的日，逐日字段聚合正确。
    func testAggregatesPerDay() {
        let episodes = [
            AnxietyEpisode(startTime: dayDate(offset: -1, hour: 9), intensity: 6),
            AnxietyEpisode(startTime: dayDate(offset: -1, hour: 15), intensity: 7)
        ]
        let medications = [MedicationLog(time: dayDate(offset: 0, hour: 10), medicineName: "药")]
        let sleeps = [sleep(offset: 0, minutes: 420)] // 7 小时
        let checkIns = [DailyCheckIn(date: dayDate(offset: 0, hour: 21), anxietyScore: 8)]

        let timeline = OverlayTimelineAggregator.build(
            checkIns: checkIns, episodes: episodes, medications: medications, sleepSessions: sleeps,
            range: .last7, now: now, calendar: calendar
        )
        XCTAssertFalse(timeline.isEmpty)

        let today = timeline.days.last!
        XCTAssertEqual(today.medicationCount, 1)
        XCTAssertEqual(today.anxietyScore, 8)
        XCTAssertEqual(today.sleepHours, 7.0, accuracy: 0.001)
        XCTAssertEqual(today.episodeCount, 0)

        let yesterday = timeline.days[timeline.days.count - 2]
        XCTAssertEqual(yesterday.episodeCount, 2)
        XCTAssertNil(yesterday.anxietyScore)
    }

    // 多条 check-in 同日取 updatedAt 最新的焦虑分。
    func testLatestCheckInWins() {
        let older = DailyCheckIn(date: dayDate(offset: 0, hour: 8), anxietyScore: 3,
                                 createdAt: dayDate(offset: 0, hour: 8), updatedAt: dayDate(offset: 0, hour: 8))
        let newer = DailyCheckIn(date: dayDate(offset: 0, hour: 20), anxietyScore: 9,
                                 createdAt: dayDate(offset: 0, hour: 20), updatedAt: dayDate(offset: 0, hour: 20))
        let timeline = OverlayTimelineAggregator.build(
            checkIns: [older, newer], episodes: [], medications: [], sleepSessions: [],
            range: .last7, now: now, calendar: calendar
        )
        XCTAssertEqual(timeline.days.last?.anxietyScore, 9)
    }

    // 睡眠轴上限：无睡眠时至少 8；有更长睡眠时取最大值。
    func testSleepAxisMax() {
        let empty = OverlayTimelineAggregator.build(
            checkIns: [], episodes: [], medications: [], sleepSessions: [],
            range: .last7, now: now, calendar: calendar
        )
        XCTAssertEqual(empty.sleepAxisMax, 8)

        let long = OverlayTimelineAggregator.build(
            checkIns: [], episodes: [], medications: [], sleepSessions: [sleep(offset: 0, minutes: 600)],
            range: .last7, now: now, calendar: calendar
        )
        XCTAssertEqual(long.sleepAxisMax, 10, accuracy: 0.001)
    }
}
