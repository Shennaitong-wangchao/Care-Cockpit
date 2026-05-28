import UserNotifications
import XCTest
@testable import CareCockpit

final class ReminderSettingsTests: XCTestCase {
    func testReminderSettingsEncodeDecode() throws {
        let settings = ReminderSettingsDTO(isDailyCheckInEnabled: true, dailyHour: 21, dailyMinute: 15)

        let data = try JSONEncoder().encode(settings)
        let decoded = try JSONDecoder().decode(ReminderSettingsDTO.self, from: data)

        XCTAssertEqual(decoded.isDailyCheckInEnabled, true)
        XCTAssertEqual(decoded.dailyHour, 21)
        XCTAssertEqual(decoded.dailyMinute, 15)
    }

    func testDefaultReminderSettingsCreateNoRequests() {
        XCTAssertEqual(LocalNotificationManager.requests(for: ReminderSettingsDTO()).count, 0)
    }

    func testReminderRequestsUseLowPressureCopy() {
        let settings = ReminderSettingsDTO(isDailyCheckInEnabled: true, isWeeklyReviewEnabled: true)
        let requests = LocalNotificationManager.requests(for: settings)

        XCTAssertEqual(requests.count, 2)
        XCTAssertTrue(requests.contains { $0.body == "可以轻轻记录一下今天的状态。" })
        XCTAssertTrue(requests.contains { $0.body == "本周回顾可以帮你整理复查材料。" })
        XCTAssertTrue(requests.allSatisfy(LocalNotificationManager.contentIsSafe))
    }

    func testDoctorVisitReminderUsesPreparationCopyOnly() {
        let settings = ReminderSettingsDTO(
            isDoctorVisitReminderEnabled: true,
            doctorVisitDate: Date(timeIntervalSince1970: 1_700_000_000)
        )

        let request = LocalNotificationManager.requests(for: settings).first

        XCTAssertEqual(request?.identifier, LocalNotificationManager.doctorVisitIdentifier)
        XCTAssertEqual(request?.body, "复查前可以整理一下最近记录。")
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: request?.body ?? ""), [])
    }

    func testPermissionStatusMapping() {
        XCTAssertEqual(LocalNotificationManager.permissionState(from: .notDetermined), .notDetermined)
        XCTAssertEqual(LocalNotificationManager.permissionState(from: .denied), .denied)
        XCTAssertEqual(LocalNotificationManager.permissionState(from: .authorized), .authorized)
        XCTAssertEqual(LocalNotificationManager.permissionState(from: .provisional), .provisional)
    }
}
