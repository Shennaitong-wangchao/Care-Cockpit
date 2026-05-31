package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.domain.service.ReportGenerator
import com.shennaitong.carecockpit.domain.service.WeeklyReviewGenerator
import com.shennaitong.carecockpit.reminders.ReminderRequestFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 迁移自 iOS CareCockpitTests/SafetyTextPolicyTests.swift。
// 被测：core.SafetyTextPolicy（禁用表达检测 + 否定前缀豁免）。
class SafetyTextPolicyTest {

    @Test
    fun testForbiddenPhraseDetection() {
        // 单条违规词应被原样检出；isAllowed 对违规文本返回 false。
        assertEquals(listOf("你应该自行调整"), SafetyTextPolicy.forbiddenMatches("你应该自行调整"))
        assertFalse(SafetyTextPolicy.isAllowed("应当停药"))
    }

    @Test
    fun testNegatedPhraseIsAllowed() {
        // 否定表达不应被误判为违规。
        assertTrue(SafetyTextPolicy.isAllowed("不建议服药，请以医生判断为准。"))
        assertTrue(SafetyTextPolicy.isAllowed("无需加药。"))
    }

    @Test
    fun testNegationDoesNotMaskRealForbiddenPhraseElsewhere() {
        // 一处被否定豁免，但另一处真实出现仍要被检出。
        val text = "虽然不建议服药，但医生应当停药。"
        assertFalse(SafetyTextPolicy.isAllowed(text))
        assertTrue(SafetyTextPolicy.forbiddenMatches(text).contains("应当停药"))
        assertFalse(SafetyTextPolicy.forbiddenMatches(text).contains("建议服药"))
    }

    @Test
    fun testSafeBoundaryTextIsAllowed() {
        // 合规的边界声明文本应被放行。
        assertTrue(SafetyTextPolicy.isAllowed("请向医生确认，用药方案请以医生判断为准。"))
    }

    @Test
    fun testGeneratedReportIsAllowed() {
        // 自动生成的复查包不应命中任何高风险表达。
        val text = ReportGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7
        )
        assertTrue(SafetyTextPolicy.isAllowed(text))
    }

    @Test
    fun testGeneratedWeeklyReviewIsAllowed() {
        // 自动生成的周回顾不应命中任何高风险表达。
        val text = WeeklyReviewGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList()
        )
        assertTrue(SafetyTextPolicy.isAllowed(text))
    }

    @Test
    fun testNotificationContentIsAllowed() {
        // 全部本地提醒文案（标题+正文）都必须通过安全检查。
        val requests = ReminderRequestFactory.requests(
            ReminderSettingsDTO(isDailyCheckInEnabled = true, isWeeklyReviewEnabled = true)
        )
        assertTrue(requests.all { ReminderRequestFactory.contentIsSafe(it) })
    }
}
