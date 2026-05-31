import XCTest
@testable import CareCockpit

final class WeeklyReviewGeneratorTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    func testEmptyDataWeeklyReview() {
        let review = WeeklyReviewGenerator.generate(episodes: [], medications: [], checkIns: [], frictions: [], now: now)

        XCTAssertTrue(review.markdown.contains("# Care Cockpit 周回顾"))
        XCTAssertTrue(review.markdown.contains("本周记录天数：0 天"))
        XCTAssertTrue(review.markdown.contains("暂无睡眠记录"))
    }

    func testWeeklyReviewWithDataContainsKeyOverview() {
        let review = WeeklyReviewGenerator.generate(
            episodes: [AnxietyEpisode(startTime: now, intensity: 8, triggers: ["学习"], copingActions: ["喝水"])],
            medications: [],
            checkIns: [DailyCheckIn(date: now, energyScore: 3, sleepHours: 6, startupDifficulty: 7)],
            frictions: [StudyFrictionLog(time: now, plannedTask: "数学", frictionTypes: ["任务太大"])],
            now: now
        )

        XCTAssertTrue(review.markdown.contains("焦虑高峰"))
        XCTAssertTrue(review.markdown.contains("精力低谷"))
        XCTAssertTrue(review.markdown.contains("启动困难概况"))
        XCTAssertTrue(review.markdown.contains("下周可以继续观察"))
    }

    func testWeeklyReviewTopFactorsAreCorrect() {
        let review = WeeklyReviewGenerator.generate(
            episodes: [
                AnxietyEpisode(startTime: now, triggers: ["学习"], copingActions: ["喝水"]),
                AnxietyEpisode(startTime: now.addingTimeInterval(-1_000), triggers: ["学习"], copingActions: ["找家人"]),
                AnxietyEpisode(startTime: now.addingTimeInterval(-2_000), triggers: ["睡眠不足"], copingActions: ["喝水"])
            ],
            medications: [],
            checkIns: [],
            frictions: [
                StudyFrictionLog(time: now, frictionTypes: ["身体困"]),
                StudyFrictionLog(time: now, frictionTypes: ["身体困", "任务太大"])
            ],
            now: now
        )

        XCTAssertEqual(review.topTriggers.first?.0, "学习")
        XCTAssertEqual(review.topTriggers.first?.1, 2)
        XCTAssertEqual(review.topCopingActions.first?.0, "喝水")
        XCTAssertEqual(review.topFrictionTypes.first?.0, "身体困")
    }

    func testWeeklyReviewDoesNotContainShamingCopyOrForbiddenPhrases() {
        let markdown = WeeklyReviewGenerator.generateMarkdown(episodes: [], medications: [], checkIns: [], frictions: [], now: now)

        XCTAssertFalse(markdown.contains("表现不好"))
        XCTAssertFalse(markdown.contains("你差劲"))
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: markdown), [])
    }
}
