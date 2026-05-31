package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.ReportGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// 迁移自 iOS ReportGeneratorTests.swift。
// 验证 ReportGenerator.generateDoctorVisitPacketMarkdown（别名 generateMarkdown）生成的复查包 Markdown，
// 断言尽量用 contains 关键片段而非整串相等；并覆盖脱敏/安全文案分支与 topThree 排序。
class ReportGeneratorTest {

    // 对应 iOS Date(timeIntervalSince1970: 1_700_000_000)。
    private val now: Instant = Instant.ofEpochSecond(1_700_000_000)

    @Test
    fun testEmptyDataGeneratesReport() {
        val markdown = ReportGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now
        )

        assertTrue(markdown.contains("# Care Cockpit 复查包"))
        assertTrue(markdown.contains("- 焦虑发作次数：0 次"))
        assertTrue(markdown.contains("- 用药次数：0 次"))
        assertTrue(markdown.contains("以上内容来自个人记录"))
    }

    @Test
    fun testAnxietyEpisodeStatsAreCorrect() {
        val episodes = listOf(
            AnxietyEpisode(startTime = now, intensity = 4, symptoms = listOf("心慌"), triggers = listOf("学习")),
            AnxietyEpisode(startTime = now.minusSeconds(3_600), intensity = 8, symptoms = listOf("胸闷"), triggers = listOf("学习"))
        )

        val markdown = ReportGenerator.generateMarkdown(
            episodes = episodes,
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now
        )

        assertTrue(markdown.contains("- 焦虑发作次数：2 次"))
        assertTrue(markdown.contains("- 最高焦虑强度：8/10"))
        assertTrue(markdown.contains("学习（2 次）"))
    }

    @Test
    fun testMedicationCountIsCorrect() {
        val medications = listOf(
            MedicationLog(time = now, medicineName = "按医嘱药物", doseText = "按医嘱", sideEffects = listOf("困倦")),
            MedicationLog(time = now.minusSeconds(7_200), medicineName = "按医嘱药物", doseText = "按医嘱")
        )

        val markdown = ReportGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = medications,
            checkIns = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now
        )

        assertTrue(markdown.contains("- 用药次数：2 次"))
        assertTrue(markdown.contains("- 药后困倦/乏力记录次数：1 次"))
    }

    @Test
    fun testEnhancedSectionsExist() {
        val episodes = listOf(
            AnxietyEpisode(startTime = now, intensity = 8, symptoms = listOf("心慌"), triggers = listOf("学习"))
        )
        val medications = listOf(
            MedicationLog(time = now, medicineName = "按医嘱药物", doseText = "按医嘱", sideEffects = listOf("乏力"))
        )
        val frictions = listOf(
            StudyFrictionLog(
                time = now,
                subject = "数学",
                plannedTask = "错题整理",
                frictionTypes = listOf("任务太大"),
                minimumNextStep = "只打开书"
            )
        )

        val markdown = ReportGenerator.generateMarkdown(
            episodes = episodes,
            medications = medications,
            checkIns = emptyList(),
            frictions = frictions,
            range = DateRange.LAST7,
            now = now
        )

        assertTrue(markdown.contains("## 趋势摘要"))
        assertTrue(markdown.contains("## 复查问题清单"))
        assertTrue(markdown.contains("## 焦虑发作时间线"))
        assertTrue(markdown.contains("可以问问医生"))
        assertTrue(markdown.contains("启动困难是状态信号"))
    }

    @Test
    fun testReportRecordCountsRemainCorrectWithMixedData() {
        val markdown = ReportGenerator.generateMarkdown(
            episodes = listOf(AnxietyEpisode(startTime = now, intensity = 7)),
            medications = listOf(MedicationLog(time = now, medicineName = "按医嘱药物", doseText = "按医嘱")),
            checkIns = listOf(DailyCheckIn(date = now, anxietyScore = 5)),
            frictions = listOf(StudyFrictionLog(time = now, plannedTask = "数学一小节", frictionTypes = listOf("任务太大"))),
            range = DateRange.LAST7,
            now = now
        )

        assertTrue(markdown.contains("- 焦虑发作次数：1 次"))
        assertTrue(markdown.contains("- 用药次数：1 次"))
        assertTrue(markdown.contains("- 高频启动摩擦 Top 5：任务太大（1 次）"))
    }

    @Test
    fun testReportContainsSleepRecoverySection() {
        val markdown = ReportGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            sleepSessions = listOf(
                SleepSession(
                    startTime = now.minusSeconds(3_600),
                    endTime = now,
                    sleepType = "药后睡眠",
                    sleepQuality = 6,
                    wakeEnergy = 4,
                    preSleepState = listOf("药后困"),
                    afterWakeState = listOf("仍然困"),
                    relatedMedication = true
                )
            ),
            range = DateRange.LAST7,
            now = now
        )

        assertTrue(markdown.contains("## 睡眠与恢复"))
        assertTrue(markdown.contains("- 睡眠记录数量：1 条"))
        assertTrue(markdown.contains("- 药后睡眠次数：1 次"))
        assertTrue(markdown.contains("醒来还觉得困或头昏的情况出现了 1 次"))
    }

    @Test
    fun testSleepSummaryDoesNotContainForbiddenMedicalPhrases() {
        val markdown = ReportGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            sleepSessions = listOf(
                SleepSession(
                    startTime = now.minusSeconds(3_600),
                    endTime = now,
                    sleepType = "焦虑后恢复",
                    afterWakeState = listOf("头昏"),
                    relatedAnxiety = true
                )
            ),
            range = DateRange.LAST7,
            now = now
        )

        listOf("睡眠障碍", "建议服药", "病情加重", "病情好转", "建议停药", "应该调整药物").forEach {
            assertFalse(markdown.contains(it))
        }
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(markdown))
    }

    @Test
    fun testTopThreeCountsAndSortsByFrequency() {
        val result = ReportGenerator.topThree(listOf("学习", "家庭", "学习", "睡眠不足", "家庭", "家庭", ""))

        assertEquals(3, result.size)
        assertEquals("家庭", result[0].first)
        assertEquals(3, result[0].second)
        assertEquals("学习", result[1].first)
        assertEquals(2, result[1].second)
    }
}
