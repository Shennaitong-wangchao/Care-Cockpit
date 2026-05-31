package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.data.local.entity.SleepSessionOptions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.shennaitong.carecockpit.domain.service.ReportFormatting as F

// 对应 iOS Services/Report/ReportGenerator.swift。生成「复查包」Markdown。
// 文案、分节、Top N、阈值分支均与 iOS 逐行对齐。
object ReportGenerator {

    fun generateMarkdown(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        range: DateRange,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE
    ): String = generateDoctorVisitPacketMarkdown(
        episodes, medications, checkIns, frictions, sleepSessions, range, now, zone, redactionOptions
    )

    fun generateDoctorVisitPacketMarkdown(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        range: DateRange,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE
    ): String {
        val nowDate: LocalDate = now.atZone(zone).toLocalDate()
        // start = 时间窗起始日的零点（对应 iOS calendar.startOfDay）。
        val start: Instant = range.startDate(nowDate, zone).atStartOfDay(zone).toInstant()

        fun inRange(t: Instant) = !t.isBefore(start) && !t.isAfter(now)
        val scopedEpisodes = episodes.filter { inRange(it.startTime) }
        val scopedMedications = medications.filter { inRange(it.time) }
        val scopedCheckIns = checkIns.filter { inRange(it.date) }
        val scopedFrictions = frictions.filter { inRange(it.time) }
        val scopedSleepSessions = SleepSessionAggregator.sessions(range, sleepSessions, nowDate, zone)

        val episodeCount = scopedEpisodes.size
        val maxIntensity = scopedEpisodes.maxOfOrNull { it.intensity } ?: 0
        val averageIntensity = F.average(scopedEpisodes.map { it.intensity })
        val topTriggers = F.topItems(scopedEpisodes.flatMap { it.triggers }, 5)
        val topSymptoms = F.topItems(scopedEpisodes.flatMap { it.symptoms }, 5)

        val medicationCount = scopedMedications.size
        val averageSedation = F.average(scopedMedications.map { it.sedationLevel })
        val fatigueRelatedCount = scopedMedications.count { log ->
            val s = log.sideEffects.toSet()
            s.contains("困倦") || s.contains("乏力")
        }

        val sleepStats = sleepSummary(scopedSleepSessions, scopedCheckIns, range.days)
        val averageSleep = sleepStats.averageDailyTotalHours
        val averageEnergy = F.average(scopedCheckIns.map { it.energyScore })
        val averageStartupDifficulty = F.average(scopedCheckIns.map { it.startupDifficulty })
        val topFrictions = F.topItems(scopedFrictions.flatMap { it.frictionTypes }, 5)
        val minimumStepCompletionRatio = completionRatio(scopedFrictions)

        val lines = mutableListOf<String>()
        lines.add("# Care Cockpit 复查包")
        lines.add("")
        lines.add("## 数据范围")
        lines.add("- 时间范围：${range.title}（${F.format(F.mediumDateFormatter, start, zone)} - ${F.format(F.mediumDateFormatter, now, zone)}）")
        lines.add("- 生成时间：${formatDateTime(now, redactionOptions, zone)}")
        lines.add("- 数据来源记录数量：今日状态 ${scopedCheckIns.size} 条，焦虑/惊恐发作 $episodeCount 条，用药 $medicationCount 条，学习启动摩擦 ${scopedFrictions.size} 条，睡眠记录 ${scopedSleepSessions.size} 条")
        lines.add("- 安全声明：${AppConstants.MEDICAL_BOUNDARY_NOTICE}")
        lines.add("- 隐私声明：${AppConstants.PRIVACY_NOTE}")
        lines.add("- 脱敏状态：${if (redactionOptions.isRedacted) "部分敏感信息已隐藏" else "未隐藏"}")
        lines.add("")
        lines.add("## 状态概览")
        lines.add("- 焦虑发作次数：$episodeCount 次")
        lines.add("- 最高焦虑强度：$maxIntensity/10")
        lines.add("- 平均焦虑强度：${F.formatNumber(averageIntensity)}/10")
        lines.add("- 用药次数：$medicationCount 次")
        lines.add("- 平均镇静程度：${F.formatNumber(averageSedation)}/10")
        lines.add("- 药后困倦/乏力记录次数：$fatigueRelatedCount 次")
        lines.add("- 平均睡眠时长：${F.formatNumber(averageSleep)} 小时")
        lines.add("- 平均精力分：${F.formatNumber(averageEnergy)}/10")
        lines.add("- 启动困难平均分：${F.formatNumber(averageStartupDifficulty)}/10")
        lines.add("- 高频触发因素 Top 5：${F.formatTop(topTriggers)}")
        lines.add("- 高频症状 Top 5：${F.formatTop(topSymptoms)}")
        lines.add("- 高频启动摩擦 Top 5：${F.formatTop(topFrictions)}")
        lines.add("")
        lines.add("## 睡眠与恢复")
        lines.addAll(sleepRecoverySection(sleepStats, redactionOptions))
        lines.add("")
        lines.add("## 趋势摘要")
        lines.addAll(
            trendSummary(
                scopedEpisodes, scopedMedications, scopedCheckIns, scopedFrictions,
                fatigueRelatedCount, topTriggers, topFrictions, sleepStats, zone
            )
        )
        lines.add("")
        lines.add("## 用药记录")
        lines.add("下面的用药记录只供参考，不能替代医生的建议。")
        lines.add("")
        lines.add("| 时间 | 药名 | 剂量文本 | 原因 | 镇静程度 | 镇静持续时间 | 副作用 | 备注 |")
        lines.add("| --- | --- | --- | --- | --- | --- | --- | --- |")
        lines.addAll(medicationRows(scopedMedications, redactionOptions, zone))
        lines.add("")
        lines.add("## 焦虑发作时间线")
        lines.addAll(episodeTimeline(scopedEpisodes, redactionOptions, zone))
        lines.add("")
        lines.add("## 学习启动摩擦摘要")
        lines.add("- 高频摩擦类型：${F.formatTop(topFrictions)}")
        lines.add("- 常见最小动作：${F.formatTop(F.topItems(scopedFrictions.map { it.minimumNextStep }, 5))}")
        lines.add("- 最小动作完成比例：$minimumStepCompletionRatio")
        lines.add("- 启动困难是状态信号，不是人格评价。")
        lines.add("")
        lines.add("### 最近记录摘要")
        lines.addAll(recentFrictionSummaries(scopedFrictions, redactionOptions, zone))
        lines.add("")
        lines.add("## 复查问题清单")
        lines.addAll(
            doctorQuestions(
                episodeCount, medicationCount, fatigueRelatedCount, topTriggers, topFrictions, sleepStats
            )
        )
        lines.add("")
        lines.add("## 安全声明")
        lines.add("- ${AppConstants.MEDICAL_BOUNDARY_NOTICE}")
        lines.add("- ${AppConstants.URGENT_HELP_NOTICE}")
        lines.add("- 以上内容来自个人记录，仅供复查沟通参考。")

        return lines.joinToString("\n")
    }

    fun topThree(values: List<String>): List<Pair<String, Int>> = F.topItems(values, 3)

    fun topItems(values: List<String>, limit: Int): List<Pair<String, Int>> = F.topItems(values, limit)

    // PLACEHOLDER_PRIVATE_HELPERS

    private fun trendSummary(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        fatigueRelatedCount: Int,
        topTriggers: List<Pair<String, Int>>,
        topFrictions: List<Pair<String, Int>>,
        sleepStats: SleepReportSummary,
        zone: ZoneId
    ): List<String> {
        val lines = mutableListOf<String>()

        val highIntensityEpisodes = episodes.filter { it.intensity >= 7 }
        if (highIntensityEpisodes.isEmpty()) {
            lines.add("- 这段时间没有记录到 7 分及以上的焦虑发作。")
        } else {
            val periods = F.topItems(highIntensityEpisodes.map { periodLabel(it.startTime, zone) }, 3)
            lines.add("- 焦虑比较高的时候多出现在：${F.formatTop(periods)}。")
        }

        lines.add("- 比较常遇到的触发因素有：${F.formatTop(topTriggers)}。")
        lines.add("- 启动困难时常见的原因有：${F.formatTop(topFrictions)}。")
        lines.add("- 记录了 $fatigueRelatedCount 次用药后困倦或乏力。")

        if (checkIns.isNotEmpty()) {
            lines.add("- 记录了 ${checkIns.size} 条状态，方便和医生沟通。")
        }

        if (sleepStats.sessionCount > 0) {
            lines.add("- 记录了 ${sleepStats.sessionCount} 段睡眠，白天小睡 ${sleepStats.daytimeSessionCount} 次。")
            if (sleepStats.medicationSleepCount > 0) {
                lines.add("- 药后睡眠记录了 ${sleepStats.medicationSleepCount} 次。")
            }
            if (sleepStats.anxietyRecoveryCount > 0) {
                lines.add("- 焦虑后恢复睡眠记录了 ${sleepStats.anxietyRecoveryCount} 次。")
            }
            val stillTiredCount = (sleepStats.afterWakeCounts["仍然困"] ?: 0) + (sleepStats.afterWakeCounts["头昏"] ?: 0)
            if (stillTiredCount > 0) {
                lines.add("- 醒来还觉得困或头昏的情况出现了 $stillTiredCount 次，复诊时可以告诉医生。")
            }
        }

        if (medications.isEmpty()) {
            lines.add("- 这段时间还没有用药记录。")
        }

        if (frictions.isEmpty()) {
            lines.add("- 这段时间还没有启动困难的记录。")
        }

        return lines
    }

    private fun medicationRows(
        medications: List<MedicationLog>,
        redactionOptions: ExportRedactionOptions,
        zone: ZoneId
    ): List<String> {
        val rows = medications
            .sortedByDescending { it.time }
            .take(20)
            .map { log ->
                val medicineName = if (redactionOptions.hidesMedicineName) "药物记录" else F.markdownCellFallback(log.medicineName)
                val dose = if (redactionOptions.hidesDose) "已隐藏" else F.markdownCellFallback(log.doseText)
                val duration = log.sedationDurationHours?.let { "${F.formatNumber(it)} 小时" } ?: "未记录"
                val note = if (redactionOptions.hidesDetailedNotes) "已隐藏" else F.markdownCellFallback(log.note)
                "| ${formatDateTime(log.time, redactionOptions, zone)} | $medicineName | $dose | ${F.markdownCellFallback(log.reason)} | ${log.sedationLevel}/10 | $duration | ${F.formatList(log.sideEffects)} | $note |"
            }
        return if (rows.isEmpty()) listOf("| 暂无记录 | - | - | - | - | - | - | - |") else rows
    }

    private fun episodeTimeline(
        episodes: List<AnxietyEpisode>,
        redactionOptions: ExportRedactionOptions,
        zone: ZoneId
    ): List<String> {
        val lines = episodes
            .sortedByDescending { it.startTime }
            .take(20)
            .map { episode ->
                val note = if (redactionOptions.hidesDetailedNotes) "已隐藏" else F.shortFallback(episode.note)
                "- ${formatDateTime(episode.startTime, redactionOptions, zone)}：强度 ${episode.intensity}/10；症状：${F.formatList(episode.symptoms)}；触发因素：${F.formatList(episode.triggers)}；应对方式：${F.formatList(episode.copingActions)}；是否服药：${if (episode.medicationTaken) "是" else "否"}；备注：$note"
            }
        return if (lines.isEmpty()) listOf("- 暂无记录") else lines
    }

    private fun recentFrictionSummaries(
        frictions: List<StudyFrictionLog>,
        redactionOptions: ExportRedactionOptions,
        zone: ZoneId
    ): List<String> {
        val lines = frictions
            .sortedByDescending { it.time }
            .take(8)
            .map { log ->
                val note = if (redactionOptions.hidesDetailedNotes) "已隐藏" else F.shortFallback(log.note)
                "- ${formatDateTime(log.time, redactionOptions, zone)}：${log.subject ?: "未填科目"}；原计划：${F.markdownCellFallback(log.plannedTask)}；最小动作：${F.markdownCellFallback(log.minimumNextStep)}；完成：${if (log.completedMinimumStep) "是" else "否"}；备注：$note"
            }
        return if (lines.isEmpty()) listOf("- 暂无记录") else lines
    }

    // PLACEHOLDER_2

    private fun doctorQuestions(
        episodeCount: Int,
        medicationCount: Int,
        fatigueRelatedCount: Int,
        topTriggers: List<Pair<String, Int>>,
        topFrictions: List<Pair<String, Int>>,
        sleepStats: SleepReportSummary
    ): List<String> {
        val questions = mutableListOf(
            "- 可以问问医生：接下来这段时间，哪些状态最值得继续记录？",
            "- 可以问问医生：焦虑或惊恐发作到什么程度，需要马上联系家人或医生？",
            "- 可以问问医生：睡眠、精力和启动困难之间有没有关联，需要继续留意？"
        )

        if (medicationCount > 0) {
            questions.add("- 可以问问医生：用药后的困倦、注意力下降或白天状态，还需要重点记录吗？")
            questions.add("- 可以问问医生：目前的用药记录方式，对医生判断够不够用？")
        }

        if (fatigueRelatedCount > 0) {
            questions.add("- 可以问问医生：药后困倦/乏力出现了 $fatigueRelatedCount 次，有没有影响到白天的学习和生活？")
        }

        if (sleepStats.sessionCount > 0) {
            questions.add("- 可以问问医生：白天犯困和吃药的时间有没有关系？")
            questions.add("- 可以问问医生：白天补觉比较多，是和睡眠节律、药后反应还是焦虑恢复有关？")
            questions.add("- 可以问问医生：醒来还困、头昏，复诊时需要重点跟医生说吗？")
        }

        if (episodeCount > 0) {
            questions.add("- 可以问问医生：最近焦虑/惊恐发作的情况，复诊时需要进一步评估吗？")
        }

        topTriggers.firstOrNull()?.let {
            questions.add("- 可以问问医生：「${it.first}」这个触发因素，需不需要记录得更具体一点？")
        }

        topFrictions.firstOrNull()?.let {
            questions.add("- 可以问问医生：「${it.first}」这个启动困难，和睡眠、精力或者药后状态有关系吗？")
        }

        questions.add("- 可以问问医生：复诊前如果明显不舒服，应该先联系谁，怎么描述自己的情况？")
        return questions.take(10)
    }

    private data class SleepReportSummary(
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

    private fun sleepSummary(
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

    private fun sleepRecoverySection(
        stats: SleepReportSummary,
        redactionOptions: ExportRedactionOptions
    ): List<String> {
        val lines = mutableListOf(
            "- 睡眠记录数量：${stats.sessionCount} 条",
            "- 平均每日睡眠总时长：${F.formatNumber(stats.averageDailyTotalHours)} 小时",
            "- 平均每日白天睡眠时长：${F.formatNumber(stats.averageDailyDaytimeHours)} 小时",
            "- 白天睡眠次数：${stats.daytimeSessionCount} 次",
            "- 药后睡眠次数：${stats.medicationSleepCount} 次",
            "- 焦虑后恢复睡眠次数：${stats.anxietyRecoveryCount} 次",
            "- 平均睡眠质量：${F.formatNumber(stats.averageSleepQuality)}/10",
            "- 平均醒后精力：${F.formatNumber(stats.averageWakeEnergy)}/10",
            "- 常见入睡前状态 Top 5：${F.formatTop(stats.preSleepTop)}",
            "- 常见醒后状态 Top 5：${F.formatTop(stats.afterWakeTop)}",
            "- 睡眠记录只供观察和复诊沟通参考，不是医学判断。"
        )

        if (stats.sessionCount > 0) {
            if (stats.daytimeSessionCount > 0) {
                lines.add("- 白天睡眠主要是补觉、药后睡眠或焦虑后恢复。")
            }
            if (stats.medicationSleepCount > 0) {
                lines.add("- 药后睡眠记录了 ${stats.medicationSleepCount} 次。")
            }
            val stillTiredCount = (stats.afterWakeCounts["仍然困"] ?: 0) + (stats.afterWakeCounts["头昏"] ?: 0)
            if (stillTiredCount > 0) {
                lines.add("- 醒来还觉得困或头昏的情况出现了 $stillTiredCount 次，复诊时可以告诉医生。")
            }
        }

        return lines
    }

    private fun completionRatio(frictions: List<StudyFrictionLog>): String {
        if (frictions.isEmpty()) return "暂无记录"
        val completed = frictions.count { it.completedMinimumStep }
        return "$completed/${frictions.size}（${F.formatNumber(completed.toDouble() / frictions.size * 100)}%）"
    }

    private fun formatDateTime(date: Instant, redactionOptions: ExportRedactionOptions, zone: ZoneId): String {
        val formatter = if (redactionOptions.hidesExactTime) F.shortDateFormatter else F.shortDateTimeFormatter
        return F.format(formatter, date, zone)
    }

    // 时段标签：按小时分上午/下午/晚上/深夜（对应 iOS periodLabel）。
    private fun periodLabel(date: Instant, zone: ZoneId): String {
        val hour = date.atZone(zone).hour
        return when (hour) {
            in 5..11 -> "上午"
            in 12..17 -> "下午"
            in 18..22 -> "晚上"
            else -> "深夜/凌晨"
        }
    }
}
