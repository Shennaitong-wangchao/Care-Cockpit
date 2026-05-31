package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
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
import java.time.ZoneId

// 迁移自 iOS CareCockpitTests/DoctorVisitPacketTests.swift。
// 验证 ReportGenerator 生成的「复查包」Markdown：分节内容、安全文案、SafetyTextPolicy 合规、脱敏行为。
class DoctorVisitPacketTest {

    // 对应 iOS Date(timeIntervalSince1970: 1_700_000_000)。
    private val now: Instant = Instant.ofEpochSecond(1_700_000_000L)

    // iOS 测试隐式使用设备日历/时区，这里固定为系统时区，与被测函数默认签名一致。
    private val zone: ZoneId = ZoneId.systemDefault()

    @Test
    fun testEmptyDataGeneratesDoctorVisitPacket() {
        val markdown = packet()

        assertTrue(markdown.contains("# Care Cockpit 复查包"))
        assertTrue(markdown.contains("## 数据范围"))
        assertTrue(markdown.contains("## 安全声明"))
        assertTrue(markdown.contains("- 焦虑发作次数：0 次"))
    }

    @Test
    fun testPacketContainsAllRequiredSectionsWithData() {
        val markdown = packet(
            episodes = listOf(
                AnxietyEpisode(startTime = now, intensity = 8, symptoms = listOf("心慌"), triggers = listOf("学习"))
            ),
            medications = listOf(
                MedicationLog(time = now, medicineName = "按医嘱药物", doseText = "按医嘱", sideEffects = listOf("困倦"))
            ),
            checkIns = listOf(
                DailyCheckIn(date = now, energyScore = 4, sleepHours = 6.5, startupDifficulty = 7)
            ),
            frictions = listOf(
                StudyFrictionLog(time = now, plannedTask = "数学", frictionTypes = listOf("任务太大"), minimumNextStep = "只打开书")
            )
        )

        listOf(
            "## 状态概览", "## 睡眠与恢复", "## 趋势摘要", "## 用药记录",
            "## 焦虑发作时间线", "## 学习启动摩擦摘要", "## 复查问题清单", "## 安全声明"
        ).forEach {
            assertTrue(markdown.contains(it))
        }
    }

    @Test
    fun testMedicalBoundaryCopyExists() {
        val markdown = packet(
            medications = listOf(MedicationLog(time = now, medicineName = "药物A", doseText = "1片"))
        )

        assertTrue(markdown.contains("不提供诊断、处方或用药建议"))
        assertTrue(markdown.contains("具体用药方案请听医生的"))
        assertTrue(markdown.contains("不能替代医生的建议"))
    }

    @Test
    fun testPacketDoesNotContainForbiddenMedicalPhrases() {
        val markdown = packet(
            episodes = listOf(AnxietyEpisode(startTime = now, intensity = 9, triggers = listOf("学习"))),
            medications = listOf(
                MedicationLog(time = now, medicineName = "药物A", doseText = "1片", sideEffects = listOf("乏力"))
            ),
            checkIns = listOf(DailyCheckIn(date = now, anxietyScore = 8))
        )

        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(markdown))
    }

    @Test
    fun testRecordCountsAreCorrect() {
        val markdown = packet(
            episodes = listOf(
                AnxietyEpisode(startTime = now, intensity = 4),
                AnxietyEpisode(startTime = now.minusSeconds(3_600), intensity = 8)
            ),
            medications = listOf(MedicationLog(time = now, medicineName = "药物A", doseText = "按医嘱")),
            checkIns = listOf(DailyCheckIn(date = now)),
            frictions = listOf(StudyFrictionLog(time = now, plannedTask = "整理错题"))
        )

        assertTrue(markdown.contains("今日状态 1 条，焦虑/惊恐发作 2 条，用药 1 条，学习启动摩擦 1 条，睡眠记录 0 条"))
        assertTrue(markdown.contains("- 焦虑发作次数：2 次"))
        assertTrue(markdown.contains("- 用药次数：1 次"))
    }

    @Test
    fun testPacketSleepQuestionsUseConfirmWithDoctorLanguage() {
        val markdown = packet(
            sleepSessions = listOf(
                SleepSession(startTime = now.minusSeconds(3_600), endTime = now, sleepType = "白天补觉")
            )
        )

        assertTrue(markdown.contains("白天犯困和吃药的时间有没有关系"))
        assertTrue(markdown.contains("可以问问医生"))
    }

    @Test
    fun testMedicationTableContainsCommunicationFields() {
        val markdown = packet(
            medications = listOf(
                MedicationLog(
                    time = now, medicineName = "药物A", doseText = "1片", reason = "医生安排",
                    sedationLevel = 5, sedationDurationHours = 2.0, sideEffects = listOf("困倦"), note = "饭后"
                )
            )
        )

        assertTrue(markdown.contains("| 时间 | 药名 | 剂量文本 | 原因 | 镇静程度 | 镇静持续时间 | 副作用 | 备注 |"))
        assertTrue(markdown.contains("药物A"))
        assertTrue(markdown.contains("1片"))
        assertTrue(markdown.contains("困倦"))
    }

    @Test
    fun testRedactedPacketHidesMedicineDoseNotesAndExactTime() {
        val markdown = packet(
            medications = listOf(
                MedicationLog(time = now, medicineName = "药物A", doseText = "1片", note = "详细备注")
            ),
            redactionOptions = ExportRedactionOptions(
                hidesMedicineName = true,
                hidesDose = true,
                hidesDetailedNotes = true,
                hidesExactTime = true
            )
        )

        assertFalse(markdown.contains("药物A"))
        assertFalse(markdown.contains("1片"))
        assertFalse(markdown.contains("详细备注"))
        assertTrue(markdown.contains("药物记录"))
        assertTrue(markdown.contains("已隐藏"))
    }

    @Test
    fun testNonRedactedPacketKeepsMedicineDoseAndNotes() {
        val markdown = packet(
            medications = listOf(
                MedicationLog(time = now, medicineName = "药物A", doseText = "1片", note = "详细备注")
            )
        )

        assertTrue(markdown.contains("药物A"))
        assertTrue(markdown.contains("1片"))
        assertTrue(markdown.contains("详细备注"))
    }

    // 对应 iOS 私有 packet(...) 辅助方法：固定 range/now/zone，便于各用例只传所需数据。
    private fun packet(
        episodes: List<AnxietyEpisode> = emptyList(),
        medications: List<MedicationLog> = emptyList(),
        checkIns: List<DailyCheckIn> = emptyList(),
        frictions: List<StudyFrictionLog> = emptyList(),
        sleepSessions: List<SleepSession> = emptyList(),
        redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE
    ): String = ReportGenerator.generateMarkdown(
        episodes = episodes,
        medications = medications,
        checkIns = checkIns,
        frictions = frictions,
        sleepSessions = sleepSessions,
        range = DateRange.LAST7,
        now = now,
        zone = zone,
        redactionOptions = redactionOptions
    )
}
