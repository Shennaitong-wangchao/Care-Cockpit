package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.validation.AnxietyEpisodeValidator
import com.shennaitong.carecockpit.domain.validation.DailyCheckInValidator
import com.shennaitong.carecockpit.domain.validation.MedicationLogValidator
import com.shennaitong.carecockpit.domain.validation.StudyFrictionValidator
import com.shennaitong.carecockpit.domain.validation.hasErrors
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// 迁移自 iOS ValidatorTests.swift，逐条保留每个 test 验证的行为与期望。
// 被测：domain.validation 的 5 个 Validator（plain JUnit4，无需 Robolectric）。
class ValidatorTest {

    // 药名和剂量都为空时应返回错误，且错误文案分别命中“药名”“剂量”
    @Test
    fun testMedicationLogEmptyNameAndDoseReturnErrors() {
        val messages = MedicationLogValidator.validate(
            medicineName = " ",
            doseText = "",
            sedationLevel = 5,
            sedationDurationHoursText = ""
        )

        assertTrue(messages.hasErrors)
        assertTrue(messages.any { it.text.contains("药名") })
        assertTrue(messages.any { it.text.contains("剂量") })
    }

    // 睡眠时长超出 0~24 范围（25 小时）时应返回错误，文案命中“睡眠时长”
    @Test
    fun testDailyCheckInSleepHoursOutOfRangeReturnsError() {
        val messages = DailyCheckInValidator.validate(
            moodScore = 5,
            anxietyScore = 5,
            energyScore = 5,
            sleepHours = 25.0,
            sleepQuality = 5,
            startupDifficulty = 5,
            note = ""
        )

        assertTrue(messages.hasErrors)
        assertTrue(messages.any { it.text.contains("睡眠时长") })
    }

    // 结束时间早于开始时间时应返回错误，文案命中“结束时间”
    @Test
    fun testAnxietyEpisodeEndBeforeStartReturnsError() {
        val start = Instant.now()
        val messages = AnxietyEpisodeValidator.validate(
            startTime = start,
            endTime = start.minusSeconds(60),
            intensity = 5,
            symptoms = setOf("心慌"),
            triggers = emptySet(),
            copingActions = emptySet()
        )

        assertTrue(messages.hasErrors)
        assertTrue(messages.any { it.text.contains("结束时间") })
    }

    // 原计划为空时应返回错误，文案命中“原计划”
    @Test
    fun testStudyFrictionEmptyPlannedTaskReturnsError() {
        val messages = StudyFrictionValidator.validate(
            plannedTask = "",
            minimumNextStep = "只打开书"
        )

        assertTrue(messages.hasErrors)
        assertTrue(messages.any { it.text.contains("原计划") })
    }
}
