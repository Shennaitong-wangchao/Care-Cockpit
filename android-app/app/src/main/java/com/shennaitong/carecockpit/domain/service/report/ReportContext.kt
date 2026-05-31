package com.shennaitong.carecockpit.domain.service.report

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.data.local.entity.SleepSessionOptions
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import com.shennaitong.carecockpit.domain.service.ReportFormatting as F
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// AD4 导出管线第一阶段「选数据 + 统计」的产物。
// 把原 ReportGenerator.generateDoctorVisitPacketMarkdown 顶部的过滤与统计逻辑收敛到这里，
// 让每个 ReportSection 只读 Context、专注「排版 + 渲染」，新增 section 不必重算数据（AD4 插件化）。
// 字段含义与计算口径与 iOS ReportGenerator 顶部逐行对齐，保证默认输出双端一致（R9）。
class ReportContext private constructor(
    val range: DateRange,
    val now: Instant,
    val zone: ZoneId,
    val redactionOptions: ExportRedactionOptions,
    // 时间窗起始日零点（对应 iOS range.startDate -> startOfDay）。
    val start: Instant,
    // 已按时间窗过滤的五类记录（睡眠走归日聚合）。
    val scopedEpisodes: List<AnxietyEpisode>,
    val scopedMedications: List<MedicationLog>,
    val scopedCheckIns: List<DailyCheckIn>,
    val scopedFrictions: List<StudyFrictionLog>,
    val scopedSleepSessions: List<SleepSession>,
    // 焦虑统计。
    val episodeCount: Int,
    val maxIntensity: Int,
    val averageIntensity: Double,
    val topTriggers: List<Pair<String, Int>>,
    val topSymptoms: List<Pair<String, Int>>,
    // 用药统计。
    val medicationCount: Int,
    val averageSedation: Double,
    val fatigueRelatedCount: Int,
    // 睡眠统计聚合。
    val sleepStats: SleepReportSummary,
    val averageSleep: Double,
    // 状态/摩擦统计。
    val averageEnergy: Double,
    val averageStartupDifficulty: Double,
    val topFrictions: List<Pair<String, Int>>,
    val minimumStepCompletionRatio: String
) {
    // 日期/时间格式化：脱敏隐藏精确时间时退化为只到日（对应 iOS formatDateTime）。
    fun formatDateTime(date: Instant): String {
        val formatter = if (redactionOptions.hidesExactTime) F.shortDateFormatter else F.shortDateTimeFormatter
        return F.format(formatter, date, zone)
    }

    // 时段标签：按小时分上午/下午/晚上/深夜（对应 iOS periodLabel）。
    fun periodLabel(date: Instant): String {
        val hour = date.atZone(zone).hour
        return when (hour) {
            in 5..11 -> "上午"
            in 12..17 -> "下午"
            in 18..22 -> "晚上"
            else -> "深夜/凌晨"
        }
    }

    companion object {
        // 选数据 + 统计：与 iOS ReportGenerator 顶部逐行对齐。
        fun build(
            episodes: List<AnxietyEpisode>,
            medications: List<MedicationLog>,
            checkIns: List<DailyCheckIn>,
            frictions: List<StudyFrictionLog>,
            sleepSessions: List<SleepSession>,
            range: DateRange,
            now: Instant,
            zone: ZoneId,
            redactionOptions: ExportRedactionOptions
        ): ReportContext {
            val nowDate: LocalDate = now.atZone(zone).toLocalDate()
            val start: Instant = range.startDate(nowDate, zone).atStartOfDay(zone).toInstant()

            fun inRange(t: Instant) = !t.isBefore(start) && !t.isAfter(now)
            val scopedEpisodes = episodes.filter { inRange(it.startTime) }
            val scopedMedications = medications.filter { inRange(it.time) }
            val scopedCheckIns = checkIns.filter { inRange(it.date) }
            val scopedFrictions = frictions.filter { inRange(it.time) }
            val scopedSleepSessions = SleepSessionAggregator.sessions(range, sleepSessions, nowDate, zone)

            val fatigueRelatedCount = scopedMedications.count { log ->
                val s = log.sideEffects.toSet()
                s.contains("困倦") || s.contains("乏力")
            }
            val sleepStats = buildSleepSummary(scopedSleepSessions, scopedCheckIns, range.days)

            return ReportContext(
                range = range,
                now = now,
                zone = zone,
                redactionOptions = redactionOptions,
                start = start,
                scopedEpisodes = scopedEpisodes,
                scopedMedications = scopedMedications,
                scopedCheckIns = scopedCheckIns,
                scopedFrictions = scopedFrictions,
                scopedSleepSessions = scopedSleepSessions,
                episodeCount = scopedEpisodes.size,
                maxIntensity = scopedEpisodes.maxOfOrNull { it.intensity } ?: 0,
                averageIntensity = F.average(scopedEpisodes.map { it.intensity }),
                topTriggers = F.topItems(scopedEpisodes.flatMap { it.triggers }, 5),
                topSymptoms = F.topItems(scopedEpisodes.flatMap { it.symptoms }, 5),
                medicationCount = scopedMedications.size,
                averageSedation = F.average(scopedMedications.map { it.sedationLevel }),
                fatigueRelatedCount = fatigueRelatedCount,
                sleepStats = sleepStats,
                averageSleep = sleepStats.averageDailyTotalHours,
                averageEnergy = F.average(scopedCheckIns.map { it.energyScore }),
                averageStartupDifficulty = F.average(scopedCheckIns.map { it.startupDifficulty }),
                topFrictions = F.topItems(scopedFrictions.flatMap { it.frictionTypes }, 5),
                minimumStepCompletionRatio = completionRatio(scopedFrictions)
            )
        }

        // 对应 iOS sleepSummary。
        private fun buildSleepSummary(
            sleepSessions: List<SleepSession>,
            checkIns: List<DailyCheckIn>,
            rangeDays: Int
        ): SleepReportSummary {
            val totalMinutes = SleepSessionAggregator.totalMinutes(sleepSessions)
            val daytimeSessions = sleepSessions.filter { SleepSessionOptions.isDaytimeSleepType(it.sleepType) }
            val daytimeMinutes = SleepSessionAggregator.daytimeMinutes(sleepSessions)
            val fallbackAverage = if (sleepSessions.isEmpty()) F.average(checkIns.map { it.sleepHours }) else 0.0
            val divisor = maxOf(rangeDays, 1).toDouble()
            val afterWakeCounts = F.countItems(sleepSessions.flatMap { it.afterWakeState })

            return SleepReportSummary(
                sessionCount = sleepSessions.size,
                averageDailyTotalHours = if (sleepSessions.isEmpty()) fallbackAverage else totalMinutes / 60.0 / divisor,
                averageDailyDaytimeHours = daytimeMinutes / 60.0 / divisor,
                daytimeSessionCount = daytimeSessions.size,
                medicationSleepCount = sleepSessions.count { it.sleepType == "药后睡眠" || it.relatedMedication },
                anxietyRecoveryCount = sleepSessions.count { it.sleepType == "焦虑后恢复" || it.relatedAnxiety },
                averageSleepQuality = F.average(sleepSessions.map { it.sleepQuality }),
                averageWakeEnergy = F.average(sleepSessions.map { it.wakeEnergy }),
                preSleepTop = F.topItems(sleepSessions.flatMap { it.preSleepState }, 5),
                afterWakeTop = F.topItems(sleepSessions.flatMap { it.afterWakeState }, 5),
                afterWakeCounts = afterWakeCounts
            )
        }

        // 对应 iOS completionRatio。
        private fun completionRatio(frictions: List<StudyFrictionLog>): String {
            if (frictions.isEmpty()) return "暂无记录"
            val completed = frictions.count { it.completedMinimumStep }
            return "$completed/${frictions.size}（${F.formatNumber(completed.toDouble() / frictions.size * 100)}%）"
        }
    }
}

// 睡眠统计聚合结果（原 ReportGenerator 私有 struct 上提到管线包，供睡眠/趋势 section 共享）。
// 字段与 iOS SleepReportSummary 逐字段对齐。
data class SleepReportSummary(
    val sessionCount: Int,
    val averageDailyTotalHours: Double,
    val averageDailyDaytimeHours: Double,
    val daytimeSessionCount: Int,
    val medicationSleepCount: Int,
    val anxietyRecoveryCount: Int,
    val averageSleepQuality: Double,
    val averageWakeEnergy: Double,
    val preSleepTop: List<Pair<String, Int>>,
    val afterWakeTop: List<Pair<String, Int>>,
    val afterWakeCounts: Map<String, Int>
)
