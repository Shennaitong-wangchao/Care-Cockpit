package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.data.local.entity.SleepSessionOptions
import com.shennaitong.carecockpit.domain.model.SleepSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// 对应 iOS SleepSessionAggregator。睡眠记录的统计与归日逻辑集中在这里。
// iOS 用 Date + Calendar.startOfDay；这里用 LocalDate + ZoneId 表达「归到哪一天」，避免 Instant 时区歧义。
object SleepSessionAggregator {

    private fun Instant.toLocalDate(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()

    // 归日口径：跨午夜睡眠按醒来时间归日（昨夜 23:00 睡、今早 07:00 醒，算今天）。没有结束时间时回退到开始时间。
    // 边界：醒来时间正好是午夜整点（00:00:00）时归到前一天——这一觉在午夜结束，属于前夜。
    fun attributionDate(session: SleepSession, zone: ZoneId = ZoneId.systemDefault()): LocalDate {
        val reference = session.endTime ?: session.startTime
        val zoned = reference.atZone(zone)
        val dayStart = zoned.toLocalDate().atStartOfDay(zone).toInstant()
        if (session.endTime != null && reference == dayStart) {
            return reference.toLocalDate(zone).minusDays(1)
        }
        return reference.toLocalDate(zone)
    }

    fun sessions(
        on: LocalDate,
        from: List<SleepSession>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<SleepSession> =
        from.filter { attributionDate(it, zone) == on }

    fun sessions(
        range: DateRange,
        from: List<SleepSession>,
        now: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<SleepSession> {
        val start = range.startDate(now, zone)
        return from.filter { session ->
            val day = attributionDate(session, zone)
            !day.isBefore(start) && !day.isAfter(now)
        }
    }

    fun groupedByDay(
        sessions: List<SleepSession>,
        zone: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, List<SleepSession>> =
        sessions.groupBy { attributionDate(it, zone) }

    fun totalMinutes(sessions: List<SleepSession>): Int =
        sessions.mapNotNull { it.effectiveDurationMinutes }.sum()

    fun daytimeMinutes(sessions: List<SleepSession>): Int =
        sessions
            .filter { SleepSessionOptions.isDaytimeSleepType(it.sleepType) }
            .mapNotNull { it.effectiveDurationMinutes }
            .sum()

    fun latest(sessions: List<SleepSession>): SleepSession? =
        sessions.maxByOrNull { (it.endTime ?: it.startTime).toEpochMilli() }
}
