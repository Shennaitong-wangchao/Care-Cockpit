package com.shennaitong.carecockpit.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.QuestionListItem
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.service.QuestionListService
import com.shennaitong.carecockpit.domain.service.ReviewTimelineService
import com.shennaitong.carecockpit.domain.service.TimelineEntry
import com.shennaitong.carecockpit.domain.service.VisitPrepItem
import com.shennaitong.carecockpit.domain.service.VisitPrepService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * 复查准备页 ViewModel（C2 临床可视化 / C3 问诊清单 / C5 复查时间线 / C7 复查前准备）。
 * 对应 iOS VisitPrepView 的聚合逻辑：合并仓库记录流，按所选时间范围生成各模块数据。
 *
 * 问诊清单/复查前准备的「勾选」是会话内 UI 状态，不入库（契约 §3b：QuestionListItem 可不进备份）。
 * 勾选用确定性 id（QuestionListService/VisitPrepService 派生）做键，记录变化重算时勾选不丢。
 */
@HiltViewModel
class VisitPrepViewModel @Inject constructor(
    repository: CareCockpitRepository
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    // 用户驱动：时间范围。默认最近 14 天，与复查包默认一致。
    private val selectedRange = MutableStateFlow(DateRange.LAST14)

    // 勾选状态（问诊清单 / 复查前准备），以条目 id 为键。
    private val checkedQuestionIds = MutableStateFlow<Set<String>>(emptySet())
    private val checkedPrepIds = MutableStateFlow<Set<String>>(emptySet())

    private data class Records(
        val episodes: List<AnxietyEpisode>,
        val medications: List<MedicationLog>,
        val sleepSessions: List<SleepSession>,
        val medicationItems: List<MedicationItem>,
        val settings: AppSettings?
    )

    private val records = combine(
        repository.episodes,
        repository.medications,
        repository.sleepSessions,
        repository.medicationItems,
        repository.settings
    ) { episodes, medications, sleeps, items, settings ->
        Records(episodes, medications, sleeps, items, settings)
    }

    /** 复查准备页 UI 状态。 */
    data class UiState(
        val selectedRange: DateRange = DateRange.LAST14,
        // C2 临床可视化：按归属日聚合的「发作频率」「白天/夜间睡眠时长」序列（供自绘图表）。
        val episodeFrequency: List<DayCount> = emptyList(),
        val sleepByDay: List<DaySleep> = emptyList(),
        // C5 复查时间线。
        val timeline: List<TimelineEntry> = emptyList(),
        // C3 问诊清单。
        val questions: List<QuestionListItem> = emptyList(),
        // C7 复查前准备。
        val prepItems: List<VisitPrepItem> = emptyList()
    )

    // 某日发作次数（C2 热力/频率图用）。
    data class DayCount(val date: LocalDate, val count: Int)

    // 某日睡眠时长小时（夜间/白天分开，C2 睡眠-状态缩略图用）。
    data class DaySleep(val date: LocalDate, val totalHours: Double)

    val uiState: StateFlow<UiState> = combine(
        records,
        selectedRange,
        checkedQuestionIds,
        checkedPrepIds
    ) { r, range, checkedQ, checkedP ->
        val now = Instant.now()
        val today = now.atZone(zone).toLocalDate()
        val start = range.startDate(today, zone)

        // C2 按日聚合发作频率。
        val episodeFrequency = buildEpisodeFrequency(r.episodes, start, today)
        val sleepByDay = buildSleepByDay(r.sleepSessions, start, today)

        // C5 时间线（按时间窗过滤）。
        val timeline = ReviewTimelineService.buildTimeline(
            episodes = r.episodes,
            medications = r.medications,
            medicationItems = r.medicationItems,
            since = start.atStartOfDay(zone).toInstant(),
            until = now
        )

        // C3 问诊清单（模板化生成，再套用会话内勾选）。
        val questions = QuestionListService.generate(
            episodes = r.episodes,
            medications = r.medications,
            checkIns = emptyList(),
            frictions = emptyList(),
            sleepSessions = r.sleepSessions,
            range = range,
            now = now,
            zone = zone
        ).map { it.copy(isChecked = checkedQ.contains(it.id.toString())) }

        // C7 复查前准备（依现有数据推断默认勾选，再叠加用户勾选）。
        val prepItems = VisitPrepService.generate(
            hasExportReady = false,
            hasQuestionList = questions.any { it.isChecked },
            settings = r.settings
        ).map { it.copy(isDone = it.isDone || checkedP.contains(it.id.toString())) }

        UiState(
            selectedRange = range,
            episodeFrequency = episodeFrequency,
            sleepByDay = sleepByDay,
            timeline = timeline,
            questions = questions,
            prepItems = prepItems
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState()
    )

    fun setRange(range: DateRange) {
        selectedRange.value = range
    }

    // 切换问诊清单某条勾选（会话内状态）。
    fun toggleQuestion(id: String) {
        checkedQuestionIds.value = checkedQuestionIds.value.toggle(id)
    }

    // 切换复查前准备某条勾选（会话内状态）。
    fun togglePrep(id: String) {
        checkedPrepIds.value = checkedPrepIds.value.toggle(id)
    }

    private fun Set<String>.toggle(id: String): Set<String> =
        if (contains(id)) this - id else this + id

    // 按归属日统计发作次数，覆盖整个区间（无发作的日子补 0，便于图表连续）。
    private fun buildEpisodeFrequency(
        episodes: List<AnxietyEpisode>,
        start: LocalDate,
        today: LocalDate
    ): List<DayCount> {
        val grouped = episodes
            .map { it.startTime.atZone(zone).toLocalDate() }
            .filter { !it.isBefore(start) && !it.isAfter(today) }
            .groupingBy { it }
            .eachCount()
        return generateDays(start, today).map { DayCount(it, grouped[it] ?: 0) }
    }

    // 按归属日统计睡眠总时长（小时）。
    private fun buildSleepByDay(
        sleeps: List<SleepSession>,
        start: LocalDate,
        today: LocalDate
    ): List<DaySleep> {
        val byDay = com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
            .groupedByDay(sleeps, zone)
        return generateDays(start, today).map { day ->
            val minutes = byDay[day]?.mapNotNull { it.effectiveDurationMinutes }?.sum() ?: 0
            DaySleep(day, minutes / 60.0)
        }
    }

    private fun generateDays(start: LocalDate, today: LocalDate): List<LocalDate> {
        val days = mutableListOf<LocalDate>()
        var d = start
        while (!d.isAfter(today)) {
            days.add(d)
            d = d.plusDays(1)
        }
        return days
    }
}
