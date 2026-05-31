package com.shennaitong.carecockpit.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

// 今日仪表盘 UI 状态：聚合「今日打卡」与「今日睡眠」两条流的计算结果。
// 对应 iOS DashboardView 里的 @Query + 计算属性（todayCheckIn / todaySleepSessions）。
data class DashboardUiState(
    // 今天的每日打卡，null 表示今天还没记录（对应 iOS todayCheckIn）。
    val todayCheckIn: DailyCheckIn? = null,
    // 归到今天的睡眠记录（对应 iOS todaySleepSessions）。
    val todaySleepSessions: List<SleepSession> = emptyList()
) {
    // 今天睡眠总时长（分钟），对应 iOS SleepSessionAggregator.totalMinutes。
    val totalSleepMinutes: Int
        get() = SleepSessionAggregator.totalMinutes(todaySleepSessions)

    // 白天小睡时长（分钟），对应 iOS SleepSessionAggregator.daytimeMinutes。
    val daytimeSleepMinutes: Int
        get() = SleepSessionAggregator.daytimeMinutes(todaySleepSessions)

    // 最近一次睡眠，对应 iOS SleepSessionAggregator.latest。
    val latestSleep: SleepSession?
        get() = SleepSessionAggregator.latest(todaySleepSessions)
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    repository: CareCockpitRepository
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    // 聚合 repository 各流算今日概览：
    // - checkIns：取出归属于今天的那条（对应 iOS Calendar.isDateInToday）。
    // - sleepSessions：用 SleepSessionAggregator 归日筛出今天的记录。
    val uiState: StateFlow<DashboardUiState> = combine(
        repository.checkIns,
        repository.sleepSessions
    ) { checkIns, sleepSessions ->
        val today = LocalDate.now(zone)
        val todayCheckIn = checkIns.firstOrNull { it.date.atZone(zone).toLocalDate() == today }
        val todaySleep = SleepSessionAggregator.sessions(on = today, from = sleepSessions, zone = zone)
        DashboardUiState(
            todayCheckIn = todayCheckIn,
            todaySleepSessions = todaySleep
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )
}
