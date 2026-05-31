package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.QuestionListService
import com.shennaitong.carecockpit.domain.service.ReportGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

// C1 临床摘要增强结构 + C3 问诊清单的单测。覆盖：
// - 临床管线包含「主诉摘要」且各核心分节齐全。
// - 临床/默认两条管线均过 SafetyTextPolicy 与 R6 因果禁词扫描。
// - 问诊清单按记录量模板化生成，确定性 id，且全部是转介式、无因果禁词。
class ReportPipelineAndQuestionListTest {

    private val now: Instant = Instant.ofEpochSecond(1_700_000_000L)
    private val zone: ZoneId = ZoneId.systemDefault()

    // R6 硬因果禁词（与 INSIGHT_TEMPLATES.md §禁词 对齐）。
    private val causalWords = listOf(
        "因为", "所以", "导致", "引发", "会引起", "造成", "使得", "因此",
        "说明你", "意味着你", "表明你", "证明"
    )

    private fun sampleEpisodes(count: Int): List<AnxietyEpisode> =
        (0 until count).map {
            AnxietyEpisode(
                startTime = now.minusSeconds(it * 3_600L),
                intensity = 6 + (it % 4),
                symptoms = listOf("心慌"),
                triggers = listOf("学习")
            )
        }

    @Test
    fun testClinicalSummaryContainsChiefComplaintAndSections() {
        val markdown = ReportGenerator.generateClinicalSummaryMarkdown(
            episodes = sampleEpisodes(3),
            medications = listOf(MedicationLog(time = now, medicineName = "药物A", doseText = "1片", sideEffects = listOf("困倦"))),
            checkIns = listOf(DailyCheckIn(date = now)),
            frictions = listOf(StudyFrictionLog(time = now, plannedTask = "数学", frictionTypes = listOf("任务太大"))),
            sleepSessions = listOf(SleepSession(startTime = now.minusSeconds(3_600), endTime = now, sleepType = "药后睡眠", relatedMedication = true)),
            range = DateRange.LAST14,
            now = now,
            zone = zone
        )

        assertTrue(markdown.contains("# Care Cockpit 复查包"))
        // 临床增强结构特有的「主诉摘要」节。
        assertTrue(markdown.contains("## 主诉摘要"))
        assertTrue(markdown.contains("不构成诊断或用药建议"))
        // 默认结构的核心分节也应保留。
        listOf("## 状态概览", "## 焦虑发作时间线", "## 用药记录", "## 睡眠与恢复", "## 复查问题清单", "## 安全声明").forEach {
            assertTrue("缺少分节 $it", markdown.contains(it))
        }
    }

    @Test
    fun testClinicalSummaryHasNoForbiddenOrCausalPhrases() {
        val markdown = ReportGenerator.generateClinicalSummaryMarkdown(
            episodes = sampleEpisodes(6),
            medications = listOf(MedicationLog(time = now, medicineName = "药物A", doseText = "1片", sideEffects = listOf("乏力"))),
            checkIns = listOf(DailyCheckIn(date = now)),
            frictions = listOf(StudyFrictionLog(time = now, plannedTask = "数学", frictionTypes = listOf("任务太大"))),
            sleepSessions = listOf(SleepSession(startTime = now.minusSeconds(3_600), endTime = now, sleepType = "焦虑后恢复", afterWakeState = listOf("头昏"), relatedAnxiety = true)),
            range = DateRange.LAST14,
            now = now,
            zone = zone
        )

        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(markdown))
        causalWords.forEach { word ->
            assertTrue("临床摘要不应包含因果禁词「$word」", !markdown.contains(word))
        }
    }

    @Test
    fun testQuestionListGeneratesTransferStyleQuestions() {
        val items = QuestionListService.generate(
            episodes = sampleEpisodes(6),
            medications = listOf(MedicationLog(time = now, medicineName = "药物A", doseText = "1片", sideEffects = listOf("困倦"))),
            checkIns = listOf(DailyCheckIn(date = now)),
            frictions = listOf(StudyFrictionLog(time = now, plannedTask = "数学", frictionTypes = listOf("任务太大"))),
            sleepSessions = listOf(SleepSession(startTime = now.minusSeconds(3_600), endTime = now, sleepType = "夜间睡眠", afterWakeState = listOf("仍然困"))),
            range = DateRange.LAST14,
            now = now,
            zone = zone
        )

        assertTrue("应生成多条问题", items.size >= 5)
        // 发作 6 次 ≥ 阈值 5，应出现「发作较多」转介句。
        assertTrue(items.any { it.question.contains("最近发作较多的几天") })
        // 默认全部未勾选。
        assertTrue(items.all { !it.isChecked })
        // 全部转介式、无因果禁词；整体过合规扫描。
        val joined = items.joinToString("\n") { it.question }
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(joined))
        causalWords.forEach { word ->
            assertTrue("问诊清单不应包含因果禁词「$word」", !joined.contains(word))
        }
    }

    @Test
    fun testQuestionListIsDeterministic() {
        val args = {
            QuestionListService.generate(
                episodes = sampleEpisodes(2),
                medications = emptyList(),
                checkIns = emptyList(),
                frictions = emptyList(),
                sleepSessions = emptyList(),
                range = DateRange.LAST14,
                now = now,
                zone = zone
            )
        }
        val first = args()
        val second = args()
        assertEquals(first.map { it.id }, second.map { it.id })
        assertEquals(first.map { it.question }, second.map { it.question })
    }

    @Test
    fun testQuestionListSkipsConditionalQuestionsWhenNoData() {
        val items = QuestionListService.generate(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            sleepSessions = emptyList(),
            range = DateRange.LAST14,
            now = now,
            zone = zone
        )
        // 无数据时只剩通用问题，不出现发作/用药/睡眠相关条目。
        assertTrue(items.none { it.sourceRef == "episode" })
        assertTrue(items.none { it.sourceRef == "medication" })
        assertTrue(items.none { it.sourceRef == "sleep" })
        assertTrue(items.any { it.sourceRef == "general" })
    }
}
