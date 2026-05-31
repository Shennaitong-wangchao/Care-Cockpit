package com.shennaitong.carecockpit.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.insight.InsightEngine
import com.shennaitong.carecockpit.domain.insight.InsightInput
import com.shennaitong.carecockpit.ui.trends.OverlayTimelineBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * B 桶「给自己看」ViewModel：聚合 InsightEngine 输出 + 叠合时间轴 + 标签筛选 + 月度回顾。
 * 对应 iOS Trends/Insights 页面的数据来源。所有展示文字经 InsightPresentation（只走模板，R5/R6）。
 *
 * 设计：引擎与构建器都是纯函数，这里只做「收集仓库流 -> 喂数据 -> 暴露 UI 状态」。
 * Clock 注入便于测试与确定性（today 显式取自 clock）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) : ViewModel() {

    private val zone: ZoneId = clock.zone

    data class UiState(
        // B1 时间轴窗口（7/14/30）。
        val range: DateRange = DateRange.LAST7,
        // B1 叠合时间轴数据。
        val timeline: OverlayTimelineBuilder.Timeline? = null,
        // B2/B3/B5/B7 引擎卡片渲染后的展示条目（已过模板 + 禁词兜底）。
        val cards: List<InsightPresentation.RenderedCard> = emptyList(),
        // B7 月度回顾文案（纯计数），无数据为 null。
        val monthlyReview: String? = null,
        // B6 全部可选标签（来自记录里出现过的标签）。
        val allTags: List<String> = emptyList(),
        // B6 当前选中的标签（OR 筛选；当前作用于时间轴）。
        val selectedTags: Set<String> = emptySet(),
        val isLoading: Boolean = true
    )

    private val selectedRange = MutableStateFlow(DateRange.LAST7)
    private val selectedTags = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<UiState> = combine(
        repository.checkIns,
        repository.episodes,
        repository.medications,
        repository.sleepSessions,
        combine(selectedRange, selectedTags) { range, tags -> range to tags }
    ) { checkIns, episodes, medications, sleeps, rangeAndTags ->
        val (range, tags) = rangeAndTags
        val today = LocalDate.now(clock)

        // 引擎吃全量记录（窗口由各规则内部按 today 决定，B2/B3/B5/B7 不受 B1 range/tag 影响）。
        val cards = InsightEngine.generate(
            InsightInput(
                checkIns = checkIns,
                episodes = episodes,
                medications = medications,
                sleeps = sleeps,
                frictions = emptyList(),
                today = today,
                zone = zone
            )
        )

        // B6：时间轴按选中标签过滤记录（标签作用于 check-in/发作/用药；睡眠无 tags 字段不过滤）。
        val timeline = OverlayTimelineBuilder.build(
            checkIns = TagFilter.filterCheckIns(checkIns, tags),
            episodes = TagFilter.filterEpisodes(episodes, tags),
            medications = TagFilter.filterMedications(medications, tags),
            sleepSessions = sleeps,
            range = range,
            now = today,
            zone = zone
        )

        UiState(
            range = range,
            timeline = timeline,
            cards = InsightPresentation.render(cards),
            monthlyReview = InsightPresentation.monthlyReviewText(episodes, today, zone),
            allTags = TagFilter.collectAllTags(checkIns, episodes, medications),
            selectedTags = tags,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState()
    )

    fun selectRange(range: DateRange) {
        selectedRange.value = range
    }

    // B6 标签勾选切换（OR 筛选）。
    fun toggleTag(tag: String) {
        selectedTags.value = selectedTags.value.toMutableSet().apply {
            if (contains(tag)) remove(tag) else add(tag)
        }
    }

    fun clearTags() {
        selectedTags.value = emptySet()
    }
}
