package com.shennaitong.carecockpit.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shennaitong.carecockpit.data.preferences.ReminderSettingsStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

// 设备重启后 AlarmManager 会清空已排程的闹钟，这里读回设置并重新排程（对应 iOS 由系统持久化日历通知）。
@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {
    @Inject lateinit var reminderSettingsStore: ReminderSettingsStore
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = reminderSettingsStore.load()
                scheduler.reschedule(settings)
            } finally {
                pending.finish()
            }
        }
    }
}
