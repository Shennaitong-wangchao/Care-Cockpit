import SwiftUI

struct ReminderSettingsView: View {
    @State private var settings = ReminderSettingsStore.load()
    @State private var permissionMessage: String?

    private let weekdays = [
        (1, "周日"), (2, "周一"), (3, "周二"), (4, "周三"),
        (5, "周四"), (6, "周五"), (7, "周六")
    ]

    var body: some View {
        Form {
            Section {
                Text("提醒默认关闭。开启后只使用系统本地通知，不联网、不上传，也不会提醒服药。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("每日状态记录") {
                Toggle("开启每日记录提醒", isOn: dailyEnabledBinding)
                DatePicker("提醒时间", selection: dailyTimeBinding, displayedComponents: .hourAndMinute)
                    .disabled(!settings.isDailyCheckInEnabled)
            }

            Section("每周回顾") {
                Toggle("开启每周回顾提醒", isOn: weeklyEnabledBinding)
                Picker("星期", selection: weeklyWeekdayBinding) {
                    ForEach(weekdays, id: \.0) { weekday in
                        Text(weekday.1).tag(weekday.0)
                    }
                }
                .disabled(!settings.isWeeklyReviewEnabled)
                DatePicker("提醒时间", selection: weeklyTimeBinding, displayedComponents: .hourAndMinute)
                    .disabled(!settings.isWeeklyReviewEnabled)
            }

            Section("复查前准备") {
                Toggle("开启复查准备提醒", isOn: doctorVisitEnabledBinding)
                DatePicker(
                    "复查提醒日期",
                    selection: doctorVisitDateBinding,
                    displayedComponents: [.date, .hourAndMinute]
                )
                .disabled(!settings.isDoctorVisitReminderEnabled)
            }

            if let permissionMessage {
                Section {
                    Text(permissionMessage)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .navigationTitle("本地提醒")
        .onDisappear {
            ReminderSettingsStore.save(settings)
        }
    }

    private var dailyEnabledBinding: Binding<Bool> {
        Binding(
            get: { settings.isDailyCheckInEnabled },
            set: {
                settings.isDailyCheckInEnabled = $0
                saveAndSchedule()
            }
        )
    }

    private var weeklyEnabledBinding: Binding<Bool> {
        Binding(
            get: { settings.isWeeklyReviewEnabled },
            set: {
                settings.isWeeklyReviewEnabled = $0
                saveAndSchedule()
            }
        )
    }

    private var doctorVisitEnabledBinding: Binding<Bool> {
        Binding(
            get: { settings.isDoctorVisitReminderEnabled },
            set: {
                settings.isDoctorVisitReminderEnabled = $0
                if $0 && settings.doctorVisitDate == nil {
                    settings.doctorVisitDate = Calendar.current.date(byAdding: .day, value: 7, to: Date())
                }
                saveAndSchedule()
            }
        )
    }

    private var weeklyWeekdayBinding: Binding<Int> {
        Binding(
            get: { settings.weeklyWeekday },
            set: {
                settings.weeklyWeekday = $0
                saveAndSchedule()
            }
        )
    }

    private var dailyTimeBinding: Binding<Date> {
        Binding(
            get: { date(hour: settings.dailyHour, minute: settings.dailyMinute) },
            set: {
                let components = Calendar.current.dateComponents([.hour, .minute], from: $0)
                settings.dailyHour = components.hour ?? settings.dailyHour
                settings.dailyMinute = components.minute ?? settings.dailyMinute
                saveAndSchedule()
            }
        )
    }

    private var weeklyTimeBinding: Binding<Date> {
        Binding(
            get: { date(hour: settings.weeklyHour, minute: settings.weeklyMinute) },
            set: {
                let components = Calendar.current.dateComponents([.hour, .minute], from: $0)
                settings.weeklyHour = components.hour ?? settings.weeklyHour
                settings.weeklyMinute = components.minute ?? settings.weeklyMinute
                saveAndSchedule()
            }
        )
    }

    private var doctorVisitDateBinding: Binding<Date> {
        Binding(
            get: { settings.doctorVisitDate ?? Calendar.current.date(byAdding: .day, value: 7, to: Date()) ?? Date() },
            set: {
                settings.doctorVisitDate = $0
                saveAndSchedule()
            }
        )
    }

    private func saveAndSchedule() {
        ReminderSettingsStore.save(settings)
        guard settings.isDailyCheckInEnabled || settings.isWeeklyReviewEnabled || settings.isDoctorVisitReminderEnabled else {
            LocalNotificationManager.cancelAll()
            permissionMessage = "提醒已关闭。"
            return
        }

        Task {
            do {
                let state = try await LocalNotificationManager.requestAuthorizationIfNeeded()
                guard state == .authorized || state == .provisional else {
                    await MainActor.run {
                        permissionMessage = "系统通知权限未开启。你可以继续使用记录功能，稍后也能在系统设置里开启。"
                    }
                    return
                }
                try await LocalNotificationManager.schedule(settings: settings)
                await MainActor.run {
                    permissionMessage = "提醒已更新。"
                }
            } catch {
                await MainActor.run {
                    permissionMessage = "提醒更新失败了，稍后再试一次。"
                }
            }
        }
    }

    private func date(hour: Int, minute: Int) -> Date {
        var components = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        components.hour = hour
        components.minute = minute
        return Calendar.current.date(from: components) ?? Date()
    }
}

#Preview {
    NavigationStack {
        ReminderSettingsView()
    }
}
