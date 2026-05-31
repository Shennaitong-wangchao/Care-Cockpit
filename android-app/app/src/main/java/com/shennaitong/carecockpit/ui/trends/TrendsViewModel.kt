package com.shennaitong.carecockpit.ui.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.service.TrendAggregator
import com.shennaitong.carecockpit.domain.service.TrendSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 趋势页 ViewModel，对应 iOS TrendsView 里的五组 @Query + TrendAggregator.aggregate(...)。
 * 合并仓库五条记录流，随 DateRange 切换重新聚合成 TrendSummary。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TrendsViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 页面状态：当前时间窗口 + 聚合结果。summary 为空表示尚未生成（加载中）。
    data class UiState(
        val range: DateRange = DateRange.LAST7,
        val summary: TrendSummary? = null
    )

    // 当前选中的时间窗口（7/14/30），切换后触发重新聚合。
    private val selectedRange = MutableStateFlow(DateRange.LAST7)

    /**
     * 时间窗口变化时切换到最新的记录流组合，
     * 合并 checkIns/episodes/medications/frictions/sleepSessions 五条流，
     * 调 TrendAggregator.aggregate(...) 生成 TrendSummary（对应 iOS 计算属性 summary）。
     */
    val uiState: StateFlow<UiState> = selectedRange.flatMapLatest { range ->
        combine(
            repository.checkIns,
            repository.episodes,
            repository.medications,
            repository.frictions,
            repository.sleepSessions
        ) { checkIns, episodes, medications, frictions, sleepSessions ->
            UiState(
                range = range,
                summary = TrendAggregator.aggregate(
                    checkIns = checkIns,
                    episodes = episodes,
                    medications = medications,
                    frictions = frictions,
                    sleepSessions = sleepSessions,
                    range = range
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState()
    )

    // 切换时间窗口（对应 iOS 顶部的 DateRange 分段选择器）。
    fun selectRange(range: DateRange) {
        selectedRange.value = range
    }
}
