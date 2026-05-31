package com.shennaitong.carecockpit.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.preferences.ReminderSettingsStore
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.reminders.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject

// 提醒设置页 UI 状态。对应 iOS ReminderSettingsView 的 @State settings + permissionMessage。
data class ReminderSettingsUiState(
    val settings: ReminderSettingsDTO = ReminderSettingsDTO(),
    // 底部反馈文案（对应 iOS permissionMessage），可空表示不展示。
    val permissionMessage: String? = null
) {
    // 是否有任意一类提醒开启。对应 iOS saveAndSchedule 里的 guard 条件。
    val anyEnabled: Boolean
        get() = settings.isDailyCheckInEnabled ||
            settings.isWeeklyReviewEnabled ||
            settings.isDoctorVisitReminderEnabled
}

/**
 * 提醒设置页 ViewModel，对应 iOS ReminderSettingsView 的逻辑部分。
 * 每次改动都立即保存到 ReminderSettingsStore 并调用 ReminderScheduler.reschedule，
 * 模拟 iOS 各 Binding 的 set 里调用 saveAndSchedule()。
 * 注意：通知权限（POST_NOTIFICATIONS）由 Screen 侧的运行时申请处理，
 * 这里只负责持久化、调度与反馈文案。
 */
@HiltViewModel
class ReminderSettingsViewModel @Inject constructor(
    private val store: ReminderSettingsStore,
    private val scheduler: ReminderScheduler
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReminderSettingsUiState())
    val uiState: StateFlow<ReminderSettingsUiState> = _uiState.asStateFlow()

    init {
        // 初次进入时从 store 读取已保存设置（对应 iOS ReminderSettingsStore.load()）。
        viewModelScope.launch {
            val loaded = store.load()
            _uiState.update { it.copy(settings = loaded) }
        }
    }

    // === 开关 ===

    // 每日记录提醒开关。
    fun onDailyEnabledChange(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(isDailyCheckInEnabled = enabled)) }
        persistAndReschedule()
    }

    // 每周回顾提醒开关。
    fun onWeeklyEnabledChange(enabled: Boolean) {
        _uiState.update { it.copy(settings = it.settings.copy(isWeeklyReviewEnabled = enabled)) }
        persistAndReschedule()
    }

    // 复查准备提醒开关。开启且日期为空时，默认填 7 天后（对应 iOS doctorVisitEnabledBinding）。
    fun onDoctorVisitEnabledChange(enabled: Boolean) {
        _uiState.update {
            val settings = it.settings
            val nextDate = if (enabled && settings.doctorVisitDate == null) {
                Instant.now().plus(7, ChronoUnit.DAYS)
            } else {
                settings.doctorVisitDate
            }
            it.copy(
                settings = settings.copy(
                    isDoctorVisitReminderEnabled = enabled,
                    doctorVisitDate = nextDate
                )
            )
        }
        persistAndReschedule()
    }

    // === 时间 / 星期 / 日期 ===

    // 每日提醒时间（时、分）。
    fun onDailyTimeChange(hour: Int, minute: Int) {
        _uiState.update {
            it.copy(settings = it.settings.copy(dailyHour = hour, dailyMinute = minute))
        }
        persistAndReschedule()
    }

    // 每周回顾星期（1=周日 … 7=周六，沿用 iOS/Apple 口径）。
    fun onWeeklyWeekdayChange(weekday: Int) {
        _uiState.update { it.copy(settings = it.settings.copy(weeklyWeekday = weekday)) }
        persistAndReschedule()
    }

    // 每周提醒时间（时、分）。
    fun onWeeklyTimeChange(hour: Int, minute: Int) {
        _uiState.update {
            it.copy(settings = it.settings.copy(weeklyHour = hour, weeklyMinute = minute))
        }
        persistAndReschedule()
    }

    // 复查提醒日期（含日期与时间）。
    fun onDoctorVisitDateChange(date: Instant) {
        _uiState.update { it.copy(settings = it.settings.copy(doctorVisitDate = date)) }
        persistAndReschedule()
    }

    // 用户拒绝通知权限时的提示（对应 iOS 权限未授权分支文案）。
    fun onNotificationPermissionDenied() {
        _uiState.update {
            it.copy(permissionMessage = "系统通知权限未开启。你可以继续使用记录功能，稍后也能在系统设置里开启。")
        }
    }

    // 保存设置并重排提醒。对应 iOS saveAndSchedule()：先 save，
    // 全部关闭则 cancelAll 并提示「提醒已关闭。」，否则 reschedule 并提示「提醒已更新。」。
    // ReminderScheduler.reschedule 内部已先 cancelAll 再按设置重排，全关时等价于 cancelAll。
    private fun persistAndReschedule() {
        val settings = _uiState.value.settings
        val anyEnabled = _uiState.value.anyEnabled
        viewModelScope.launch {
            store.save(settings)
            scheduler.reschedule(settings)
            _uiState.update {
                it.copy(permissionMessage = if (anyEnabled) "提醒已更新。" else "提醒已关闭。")
            }
        }
    }
}
