import Foundation
import UserNotifications

enum NotificationPermissionState: Equatable {
    case notDetermined
    case authorized
    case denied
    case provisional
    case unknown
}

struct LocalReminderRequest: Equatable {
    var identifier: String
    var title: String
    var body: String
    var dateComponents: DateComponents
    var repeats: Bool
}

enum LocalNotificationManager {
    static let dailyIdentifier = "careCockpit.dailyCheckInReminder"
    static let weeklyIdentifier = "careCockpit.weeklyReviewReminder"
    static let doctorVisitIdentifier = "careCockpit.doctorVisitReminder"

    static func requests(for settings: ReminderSettingsDTO, calendar: Calendar = .current) -> [LocalReminderRequest] {
        var requests: [LocalReminderRequest] = []

        if settings.isDailyCheckInEnabled {
            requests.append(LocalReminderRequest(
                identifier: dailyIdentifier,
                title: "Care Cockpit",
                body: "可以轻轻记录一下今天的状态。",
                dateComponents: DateComponents(hour: settings.dailyHour, minute: settings.dailyMinute),
                repeats: true
            ))
        }

        if settings.isWeeklyReviewEnabled {
            var components = DateComponents()
            components.weekday = settings.weeklyWeekday
            components.hour = settings.weeklyHour
            components.minute = settings.weeklyMinute
            requests.append(LocalReminderRequest(
                identifier: weeklyIdentifier,
                title: "Care Cockpit 周回顾",
                body: "本周回顾可以帮你整理复查材料。",
                dateComponents: components,
                repeats: true
            ))
        }

        if settings.isDoctorVisitReminderEnabled, let doctorVisitDate = settings.doctorVisitDate {
            let components = calendar.dateComponents([.year, .month, .day, .hour, .minute], from: doctorVisitDate)
            requests.append(LocalReminderRequest(
                identifier: doctorVisitIdentifier,
                title: "Care Cockpit 复查准备",
                body: "复查前可以整理一下最近记录。",
                dateComponents: components,
                repeats: false
            ))
        }

        return requests
    }

    static func permissionState(from status: UNAuthorizationStatus) -> NotificationPermissionState {
        switch status {
        case .notDetermined:
            return .notDetermined
        case .denied:
            return .denied
        case .authorized, .ephemeral:
            return .authorized
        case .provisional:
            return .provisional
        @unknown default:
            return .unknown
        }
    }

    static func contentIsSafe(_ request: LocalReminderRequest) -> Bool {
        SafetyTextPolicy.isAllowed(request.title) && SafetyTextPolicy.isAllowed(request.body)
    }

    static func currentPermissionState() async -> NotificationPermissionState {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        return permissionState(from: settings.authorizationStatus)
    }

    static func requestAuthorizationIfNeeded() async throws -> NotificationPermissionState {
        let center = UNUserNotificationCenter.current()
        let current = await center.notificationSettings().authorizationStatus
        switch permissionState(from: current) {
        case .notDetermined:
            let granted = try await center.requestAuthorization(options: [.alert, .sound, .badge])
            return granted ? .authorized : .denied
        case .authorized, .provisional:
            return .authorized
        case .denied:
            return .denied
        case .unknown:
            return .unknown
        }
    }

    static func schedule(settings: ReminderSettingsDTO) async throws {
        let state = try await requestAuthorizationIfNeeded()
        guard state == .authorized || state == .provisional else { return }

        let center = UNUserNotificationCenter.current()
        let identifiers = [dailyIdentifier, weeklyIdentifier, doctorVisitIdentifier]
        center.removePendingNotificationRequests(withIdentifiers: identifiers)

        for request in requests(for: settings) where contentIsSafe(request) {
            let content = UNMutableNotificationContent()
            content.title = request.title
            content.body = request.body
            content.sound = .default
            let trigger = UNCalendarNotificationTrigger(dateMatching: request.dateComponents, repeats: request.repeats)
            let notification = UNNotificationRequest(identifier: request.identifier, content: content, trigger: trigger)
            try await center.add(notification)
        }
    }

    static func cancelAll() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(
            withIdentifiers: [dailyIdentifier, weeklyIdentifier, doctorVisitIdentifier]
        )
    }
}
