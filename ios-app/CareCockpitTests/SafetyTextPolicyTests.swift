import XCTest
@testable import CareCockpit

final class SafetyTextPolicyTests: XCTestCase {
    func testForbiddenPhraseDetection() {
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: "你应该自行调整"), ["你应该自行调整"])
        XCTAssertFalse(SafetyTextPolicy.isAllowed("应当停药"))
    }

    func testNegatedPhraseIsAllowed() {
        // 否定表达不应被误判为违规。
        XCTAssertTrue(SafetyTextPolicy.isAllowed("不建议服药，请以医生判断为准。"))
        XCTAssertTrue(SafetyTextPolicy.isAllowed("无需加药。"))
    }

    func testNegationDoesNotMaskRealForbiddenPhraseElsewhere() {
        // 一处被否定豁免，但另一处真实出现仍要被检出。
        let text = "虽然不建议服药，但医生应当停药。"
        XCTAssertFalse(SafetyTextPolicy.isAllowed(text))
        XCTAssertTrue(SafetyTextPolicy.forbiddenMatches(in: text).contains("应当停药"))
        XCTAssertFalse(SafetyTextPolicy.forbiddenMatches(in: text).contains("建议服药"))
    }

    func testSafeBoundaryTextIsAllowed() {
        XCTAssertTrue(SafetyTextPolicy.isAllowed("请向医生确认，用药方案请以医生判断为准。"))
    }

    func testGeneratedReportIsAllowed() {
        let text = ReportGenerator.generateMarkdown(episodes: [], medications: [], checkIns: [], frictions: [], range: .last7)
        XCTAssertTrue(SafetyTextPolicy.isAllowed(text))
    }

    func testGeneratedWeeklyReviewIsAllowed() {
        let text = WeeklyReviewGenerator.generateMarkdown(episodes: [], medications: [], checkIns: [], frictions: [])
        XCTAssertTrue(SafetyTextPolicy.isAllowed(text))
    }

    func testNotificationContentIsAllowed() {
        let requests = LocalNotificationManager.requests(for: ReminderSettingsDTO(isDailyCheckInEnabled: true, isWeeklyReviewEnabled: true))
        XCTAssertTrue(requests.allSatisfy(LocalNotificationManager.contentIsSafe))
    }
}
