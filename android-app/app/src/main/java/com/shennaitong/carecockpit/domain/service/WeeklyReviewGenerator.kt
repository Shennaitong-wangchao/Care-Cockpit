package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.shennaitong.carecockpit.domain.service.ReportFormatting as F

// 对应 iOS Services/Review/WeeklyReviewGenerator.swift。生成「周回顾」Markdown 与结构化摘要。
data class WeeklyReviewSummary(
    val markdown: String,
    val recordDays: Int,
    val topTriggers: List<Pair<String, Int>>,
    val topCopingActions: List<Pair<String, Int>>,
    val topFrictionTypes: List<Pair<String, Int>>
)

object WeeklyReviewGenerator {

    fun generateMarkdown(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): String = generate(episodes, medications, checkIns, frictions, now, zone).markdown

    fun generate(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): WeeklyReviewSummary {
        val nowDate = now.atZone(zone).toLocalDate()
        val start = DateRange.LAST7.startDate(nowDate, zone).atStartOfDay(zone).toInstant()

        fun inRange(t: Instant) = !t.isBefore(start) && !t.isAfter(now)
        val scopedEpisodes = episodes.filter { inRange(it.startTime) }
        val scopedMedications = medications.filter { inRange(it.time) }
        val scopedCheckIns = checkIns.filter { inRange(it.date) }
        val scopedFrictions = frictions.filter { inRange(it.time) }

        // 记录天数：四类记录涉及的不同自然日去重计数。
        fun day(t: Instant): LocalDate = t.atZone(zone).toLocalDate()
        val recordDays = (
            scopedEpisodes.map { day(it.startTime) } +
                scopedMedications.map { day(it.time) } +
                scopedCheckIns.map { day(it.date) } +
                scopedFrictions.map { day(it.time) }
            ).toSet().size

        val topTriggers = F.topItems(scopedEpisodes.flatMap { it.triggers }, 3)
        val topCopingActions = F.topItems(scopedEpisodes.flatMap { it.copingActions }, 3)
        val topFrictionTypes = F.topItems(scopedFrictions.flatMap { it.frictionTypes }, 3)
        val maxEpisode = scopedEpisodes.maxByOrNull { it.intensity }
        val lowestEnergy = scopedCheckIns.minByOrNull { it.energyScore }
        val averageSleep = F.average(scopedCheckIns.map { it.sleepHours })
        val averageStartupDifficulty = F.average(scopedCheckIns.map { it.startupDifficulty })

        val lines = mutableListOf<String>()
        lines.add("# Care Cockpit 周回顾")
        lines.add("")
        lines.add("这一页只供你观察自己和整理复诊材料，不评价你好坏，也不给医疗或用药建议。")
        lines.add("")
        lines.add("## 本周概览")
        lines.add("- 本周记录天数：$recordDays 天")
        lines.add("- 焦虑高峰：${anxietyPeakText(maxEpisode, zone)}")
        lines.add("- 精力低谷：${energyLowText(lowestEnergy, zone)}")
        lines.add("- 睡眠概况：${sleepText(averageSleep, scopedCheckIns.size)}")
        lines.add("- 启动困难概况：${startupText(averageStartupDifficulty, scopedFrictions.size)}")
        lines.add("- 最常见触发因素：${F.formatTop(topTriggers)}")
        lines.add("- 较常记录的应对方式：${F.formatTop(topCopingActions)}")
        lines.add("")
        lines.add("## 温和观察")
        lines.add(observationText(topFrictionTypes, topTriggers))
        lines.add("")
        lines.add("## 下周可以继续观察的 3 个问题")
        lines.add("- 当任务被拆小后，启动难度是否有变化？")
        lines.add("- 哪些时间段更适合安排低压力任务？")
        lines.add("- 哪些求助或安抚方式对自己更稳定？")
        lines.add("")
        lines.add("如果出现明显不舒服或安全风险，请联系家人、医生或急救。")

        return WeeklyReviewSummary(
            markdown = lines.joinToString("\n"),
            recordDays = recordDays,
            topTriggers = topTriggers,
            topCopingActions = topCopingActions,
            topFrictionTypes = topFrictionTypes
        )
    }

    private fun anxietyPeakText(episode: AnxietyEpisode?, zone: ZoneId): String {
        if (episode == null) return "暂无焦虑/惊恐发作记录"
        return "${F.format(F.shortDateFormatter, episode.startTime, zone)} 强度 ${episode.intensity}/10"
    }

    private fun energyLowText(checkIn: DailyCheckIn?, zone: ZoneId): String {
        if (checkIn == null) return "暂无每日状态记录"
        return "${F.format(F.shortDateFormatter, checkIn.date, zone)} 精力 ${checkIn.energyScore}/10"
    }

    private fun sleepText(averageSleep: Double, count: Int): String {
        if (count <= 0) return "暂无睡眠记录"
        return "记录了 $count 天，平均 ${F.formatNumber(averageSleep)} 小时"
    }

    private fun startupText(averageStartupDifficulty: Double, frictions: Int): String {
        if (!(frictions > 0 || averageStartupDifficulty > 0)) return "暂无启动困难记录"
        return "启动困难平均 ${F.formatNumber(averageStartupDifficulty)}/10，另外记录了 $frictions 条启动困难详情"
    }

    private fun observationText(
        topFrictionTypes: List<Pair<String, Int>>,
        topTriggers: List<Pair<String, Int>>
    ): String {
        val friction = F.formatTop(topFrictionTypes)
        val triggers = F.formatTop(topTriggers)
        return "这周记录里，启动困难经常和 $friction 一起出现；焦虑触发比较常见的是 $triggers。下周可以继续观察：任务拆小之后，启动难度有没有下降。"
    }
}
