import Foundation

struct ReminderSettingsDTO: Codable, Equatable {
    var isDailyCheckInEnabled: Bool
    var dailyHour: Int
    var dailyMinute: Int
    var isWeeklyReviewEnabled: Bool
    var weeklyWeekday: Int
    var weeklyHour: Int
    var weeklyMinute: Int
    var isDoctorVisitReminderEnabled: Bool
    var doctorVisitDate: Date?

    init(
        isDailyCheckInEnabled: Bool = false,
        dailyHour: Int = 20,
        dailyMinute: Int = 30,
        isWeeklyReviewEnabled: Bool = false,
        weeklyWeekday: Int = 1,
        weeklyHour: Int = 19,
        weeklyMinute: Int = 0,
        isDoctorVisitReminderEnabled: Bool = false,
        doctorVisitDate: Date? = nil
    ) {
        self.isDailyCheckInEnabled = isDailyCheckInEnabled
        self.dailyHour = dailyHour
        self.dailyMinute = dailyMinute
        self.isWeeklyReviewEnabled = isWeeklyReviewEnabled
        self.weeklyWeekday = weeklyWeekday
        self.weeklyHour = weeklyHour
        self.weeklyMinute = weeklyMinute
        self.isDoctorVisitReminderEnabled = isDoctorVisitReminderEnabled
        self.doctorVisitDate = doctorVisitDate
    }
}

enum ReminderSettingsStore {
    private static let key = "careCockpit.reminderSettings.v1"

    static func load(defaults: UserDefaults = .standard) -> ReminderSettingsDTO {
        guard let data = defaults.data(forKey: key),
              let settings = try? JSONDecoder().decode(ReminderSettingsDTO.self, from: data) else {
            return ReminderSettingsDTO()
        }
        return settings
    }

    static func save(_ settings: ReminderSettingsDTO, defaults: UserDefaults = .standard) {
        guard let data = try? JSONEncoder().encode(settings) else { return }
        defaults.set(data, forKey: key)
    }
}
