package com.shennaitong.carecockpit.reminders

import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

// 对应 iOS LocalNotificationManager 的纯逻辑部分：根据设置算出要调度哪些提醒。
// iOS 用 UNCalendarNotificationTrigger + DateComponents；Android 用 AlarmManager + 触发时刻 Instant。
// 这里只算「下一次触发时间」，平台调度交给 ReminderScheduler。

data class LocalReminderRequest(
    val identifier: String,
    val title: String,
    val body: String,
    val triggerAtMillis: Long,
    val repeats: Boolean,
    // 重复周期（毫秒）；不重复时为 null。日提醒=1 天，周提醒=7 天。
    val repeatIntervalMillis: Long?
)

object ReminderRequestFactory {
    const val DAILY_ID = "careCockpit.dailyCheckInReminder"
    const val WEEKLY_ID = "careCockpit.weeklyReviewReminder"
    const val DOCTOR_VISIT_ID = "careCockpit.doctorVisitReminder"

    val allIdentifiers = listOf(DAILY_ID, WEEKLY_ID, DOCTOR_VISIT_ID)

    private const val DAY_MILLIS = 24L * 60 * 60 * 1000
    private const val WEEK_MILLIS = 7L * DAY_MILLIS

    fun requests(
        settings: ReminderSettingsDTO,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<LocalReminderRequest> {
        val requests = mutableListOf<LocalReminderRequest>()
        val nowLdt = LocalDateTime.ofInstant(now, zone)

        if (settings.isDailyCheckInEnabled) {
            var next = nowLdt.withHour(settings.dailyHour).withMinute(settings.dailyMinute)
                .withSecond(0).withNano(0)
            if (!next.isAfter(nowLdt)) next = next.plusDays(1)
            requests.add(
                LocalReminderRequest(
                    DAILY_ID, "Care Cockpit", "可以轻轻记录一下今天的状态。",
                    next.atZone(zone).toInstant().toEpochMilli(), true, DAY_MILLIS
                )
            )
        }

        if (settings.isWeeklyReviewEnabled) {
            // iOS weekday：1=周日…7=周六。java.time DayOfWeek：1=周一…7=周日。做一次换算。
            val targetDow = weekdayToJavaDow(settings.weeklyWeekday)
            var next = nowLdt.withHour(settings.weeklyHour).withMinute(settings.weeklyMinute)
                .withSecond(0).withNano(0)
                .with(TemporalAdjusters.nextOrSame(targetDow))
            if (!next.isAfter(nowLdt)) next = next.plusWeeks(1)
            requests.add(
                LocalReminderRequest(
                    WEEKLY_ID, "Care Cockpit 周回顾", "本周回顾可以帮你整理复查材料。",
                    next.atZone(zone).toInstant().toEpochMilli(), true, WEEK_MILLIS
                )
            )
        }

        if (settings.isDoctorVisitReminderEnabled && settings.doctorVisitDate != null) {
            requests.add(
                LocalReminderRequest(
                    DOCTOR_VISIT_ID, "Care Cockpit 复查准备", "复查前可以整理一下最近记录。",
                    settings.doctorVisitDate.toEpochMilli(), false, null
                )
            )
        }

        return requests
    }

    // 文案安全检查：标题与正文都不得命中高风险表达（对应 iOS contentIsSafe）。
    fun contentIsSafe(request: LocalReminderRequest): Boolean =
        SafetyTextPolicy.isAllowed(request.title) && SafetyTextPolicy.isAllowed(request.body)

    private fun weekdayToJavaDow(appleWeekday: Int): java.time.DayOfWeek {
        // Apple: 1=Sun,2=Mon,...,7=Sat → java DayOfWeek: Mon=1..Sun=7
        return when (appleWeekday) {
            1 -> java.time.DayOfWeek.SUNDAY
            2 -> java.time.DayOfWeek.MONDAY
            3 -> java.time.DayOfWeek.TUESDAY
            4 -> java.time.DayOfWeek.WEDNESDAY
            5 -> java.time.DayOfWeek.THURSDAY
            6 -> java.time.DayOfWeek.FRIDAY
            7 -> java.time.DayOfWeek.SATURDAY
            else -> java.time.DayOfWeek.SUNDAY
        }
    }
}
