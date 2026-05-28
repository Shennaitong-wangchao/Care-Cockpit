import XCTest
@testable import CareCockpit

final class SafetyTextPolicyTests: XCTestCase {
    func testForbiddenPhraseDetection() {
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: "你应该自行调整"), ["你应该自行调整"])
        XCTAssertFalse(SafetyTextPolicy.isAllowed("应当停药"))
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
