package com.shennaitong.carecockpit.ui.trends

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import java.time.LocalDate
import java.time.ZoneId

// B1 叠合时间轴的纯数据构建（无 Android 依赖，便于单测）。
// 把多类记录按「天」对齐到同一条时间轴：睡眠条（时长）/ 发作点 / 用药点 / 每日状态色带。
// 纯展示、纯聚合，不连因果（契约 §B1）。归日口径复用 SleepSessionAggregator / 各时间戳，与 InsightEngine 对齐（R9）。
object OverlayTimelineBuilder {

    // 单日叠合数据。各字段都是「这一天」的聚合：
    // - sleepHours：该归属日总有效睡眠小时（无则 0）。
    // - episodeCount：该日发作条数。
    // - medicationCount：该日用药条数。
    // - anxietyScore：该日最新 check-in 的焦虑分（0..10，无则 null，色带留空）。
    data class DayColumn(
        val date: LocalDate,
        val sleepHours: Double,
        val episodeCount: Int,
        val medicationCount: Int,
        val anxietyScore: Int?
    ) {
        val hasAny: Boolean
            get() = sleepHours > 0.0 || episodeCount > 0 || medicationCount > 0 || anxietyScore != null
    }

    // 整条时间轴：连续日序列（含无数据的空日，保证 x 轴等距）。
    data class Timeline(
        val days: List<DayColumn>,
        // y 轴睡眠小时上界（用于睡眠条高度归一），至少 1.0 避免除零。
        val sleepUpperHours: Double
    ) {
        val isEmpty: Boolean get() = days.none { it.hasAny }
    }

    // 构建时间轴。range 决定窗口（7/14/30），now/zone 显式传入便于测试与确定性。
    fun build(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        sleepSessions: List<SleepSession>,
        range: DateRange,
        now: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Timeline {
        val start = range.startDate(now, zone)
        val days = (0 until range.days).map { start.plusDays(it.toLong()) }

        // 各类型按归日分组。
        val episodesByDay = episodes.groupBy { it.startTime.atZone(zone).toLocalDate() }
        val medsByDay = medications.groupBy { it.time.atZone(zone).toLocalDate() }
        val sleepByDay = SleepSessionAggregator.groupedByDay(sleepSessions, zone)
        // 同日多条 check-in 取 updatedAt 最新（与 TrendAggregator 口径一致）。
        val checkInByDay = checkIns.groupBy { it.date.atZone(zone).toLocalDate() }

        val columns = days.map { day ->
            val sleepMinutes = SleepSessionAggregator.totalMinutes(sleepByDay[day] ?: emptyList())
            val latestCheckIn = (checkInByDay[day] ?: emptyList()).maxByOrNull { it.updatedAt }
            DayColumn(
                date = day,
                sleepHours = sleepMinutes / 60.0,
                episodeCount = (episodesByDay[day] ?: emptyList()).size,
                medicationCount = (medsByDay[day] ?: emptyList()).size,
                anxietyScore = latestCheckIn?.anxietyScore
            )
        }

        val maxSleep = columns.maxOfOrNull { it.sleepHours } ?: 0.0
        val upper = if (maxSleep <= 0.0) 1.0 else maxSleep * 1.1
        return Timeline(days = columns, sleepUpperHours = upper)
    }
}
