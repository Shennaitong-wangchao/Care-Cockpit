package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// 对应 iOS TrendAggregator 的各 *TrendPoint 结构。
data class DailyTrendPoint(
    val date: LocalDate,
    val anxietyScore: Double?,
    val energyScore: Double?,
    val startupDifficulty: Double?,
    val sleepHours: Double?
)

data class EpisodeTrendPoint(val date: LocalDate, val count: Int, val maxIntensity: Int)

data class MedicationTrendPoint(val date: LocalDate, val count: Int, val averageSedation: Double)

data class StudyFrictionTrendPoint(val date: LocalDate, val count: Int)

data class SleepTrendPoint(
    val date: LocalDate,
    val totalSleepHours: Double,
    val daytimeSleepHours: Double,
    val sessionCount: Int,
    val averageSleepQuality: Double,
    val averageWakeEnergy: Double
)

data class TrendSummary(
    val dailyScores: List<DailyTrendPoint>,
    val episodes: List<EpisodeTrendPoint>,
    val medications: List<MedicationTrendPoint>,
    val studyFrictions: List<StudyFrictionTrendPoint>,
    val sleep: List<SleepTrendPoint>,
    val topFrictionTypes: List<Pair<String, Int>>
)

// 对应 iOS TrendAggregator。把多类记录按天聚合成趋势点。
object TrendAggregator {

    private fun Instant.toDay(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()

    fun aggregate(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        range: DateRange,
        now: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): TrendSummary {
        val days = days(range, now)
        val daySet = days.toSet()

        val checkInsByDay = checkIns.groupBy { it.date.toDay(zone) }
        val episodesByDay = episodes.groupBy { it.startTime.toDay(zone) }
        val medicationsByDay = medications.groupBy { it.time.toDay(zone) }
        val frictionsByDay = frictions.groupBy { it.time.toDay(zone) }
        val sleepByDay = SleepSessionAggregator.groupedByDay(sleepSessions, zone)

        val dailyScores = days.map { day ->
            // 同一天多条 check-in 时取 updatedAt 最新的一条（对应 iOS sorted { $0.updatedAt > $1.updatedAt }.first）。
            val records = (checkInsByDay[day] ?: emptyList()).sortedByDescending { it.updatedAt }
            val latest = records.firstOrNull()
            val daySleep = sleepByDay[day] ?: emptyList()
            DailyTrendPoint(
                date = day,
                anxietyScore = latest?.anxietyScore?.toDouble(),
                energyScore = latest?.energyScore?.toDouble(),
                startupDifficulty = latest?.startupDifficulty?.toDouble(),
                sleepHours = if (daySleep.isEmpty()) {
                    latest?.sleepHours
                } else {
                    daySleep.mapNotNull { it.effectiveDurationMinutes }.sum() / 60.0
                }
            )
        }

        val episodePoints = days.map { day ->
            val records = episodesByDay[day] ?: emptyList()
            EpisodeTrendPoint(
                date = day,
                count = records.size,
                maxIntensity = records.maxOfOrNull { it.intensity } ?: 0
            )
        }

        val medicationPoints = days.map { day ->
            val records = medicationsByDay[day] ?: emptyList()
            MedicationTrendPoint(
                date = day,
                count = records.size,
                averageSedation = average(records.map { it.sedationLevel })
            )
        }

        val frictionPoints = days.map { day ->
            StudyFrictionTrendPoint(date = day, count = frictionsByDay[day]?.size ?: 0)
        }

        val sleepPoints = days.map { day ->
            val records = sleepByDay[day] ?: emptyList()
            val totalMinutes = SleepSessionAggregator.totalMinutes(records)
            val daytimeMinutes = SleepSessionAggregator.daytimeMinutes(records)
            SleepTrendPoint(
                date = day,
                totalSleepHours = totalMinutes / 60.0,
                daytimeSleepHours = daytimeMinutes / 60.0,
                sessionCount = records.size,
                averageSleepQuality = average(records.map { it.sleepQuality }),
                averageWakeEnergy = average(records.map { it.wakeEnergy })
            )
        }

        val scopedFrictionTags = frictions
            .filter { daySet.contains(it.time.toDay(zone)) }
            .flatMap { it.frictionTypes }

        return TrendSummary(
            dailyScores = dailyScores,
            episodes = episodePoints,
            medications = medicationPoints,
            studyFrictions = frictionPoints,
            sleep = sleepPoints,
            topFrictionTypes = topThree(scopedFrictionTags)
        )
    }

    // 计数后排序：先按出现次数降序，次数相同按字典序升序，取前 3（对应 iOS topThree）。
    fun topThree(values: List<String>): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        for (value in values) {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) continue
            counts[trimmed] = (counts[trimmed] ?: 0) + 1
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(3)
            .map { it.key to it.value }
    }

    private fun days(range: DateRange, now: LocalDate): List<LocalDate> {
        val start = range.startDate(now)
        return (0 until range.days).map { start.plusDays(it.toLong()) }
    }

    private fun average(values: List<Int>): Double {
        if (values.isEmpty()) return 0.0
        return values.sum().toDouble() / values.size
    }
}
