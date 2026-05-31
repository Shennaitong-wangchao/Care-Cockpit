package com.shennaitong.carecockpit.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// 对应 iOS LocalNotificationManager 的调度部分。用 AlarmManager 在指定时刻唤起 ReminderBroadcastReceiver。
// 重复提醒（日/周）触发后由 Receiver 重新排下一次，模拟 iOS repeats=true 的日历触发。
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        const val CHANNEL_ID = "care_cockpit_reminders"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
        const val EXTRA_BODY = "reminder_body"
        const val EXTRA_REPEAT_INTERVAL = "reminder_repeat_interval"
    }

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "记录提醒",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "每日记录、每周回顾与复查前准备提醒" }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    // 取消旧的全部提醒，再按当前设置重排（对应 iOS schedule 先 remove 再 add）。
    fun reschedule(settings: ReminderSettingsDTO) {
        ensureChannel()
        cancelAll()
        ReminderRequestFactory.requests(settings)
            .filter { ReminderRequestFactory.contentIsSafe(it) }
            .forEach { schedule(it) }
    }

    fun schedule(request: LocalReminderRequest) {
        val pending = pendingIntent(request.identifier, request)
        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                request.triggerAtMillis,
                pending
            )
        } catch (e: SecurityException) {
            // 无精确闹钟权限时退化为非精确闹钟，避免崩溃。
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, request.triggerAtMillis, pending)
        }
    }

    fun cancelAll() {
        ReminderRequestFactory.allIdentifiers.forEach { id ->
            alarmManager.cancel(pendingIntent(id, null))
        }
    }

    private fun pendingIntent(id: String, request: LocalReminderRequest?): PendingIntent {
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            putExtra(EXTRA_ID, id)
            if (request != null) {
                putExtra(EXTRA_TITLE, request.title)
                putExtra(EXTRA_BODY, request.body)
                request.repeatIntervalMillis?.let { putExtra(EXTRA_REPEAT_INTERVAL, it) }
            }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, id.hashCode(), intent, flags)
    }
}
