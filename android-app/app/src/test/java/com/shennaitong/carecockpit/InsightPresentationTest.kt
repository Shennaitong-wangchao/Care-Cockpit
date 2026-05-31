package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.insight.InsightCard
import com.shennaitong.carecockpit.domain.insight.InsightCategory
import com.shennaitong.carecockpit.domain.insight.InsightDataType
import com.shennaitong.carecockpit.domain.insight.InsightTemplates
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.ui.insights.InsightPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/**
 * B 桶展示层纯逻辑单测（契约 §3a / INSIGHT_TEMPLATES R5/R6/R7）。
 * 验证：模板渲染、缺失/禁词兜底、转介出口标记、B7 月度回顾纯计数文案。
 */
class InsightPresentationTest {

    private val zone = ZoneOffset.UTC

    private fun card(
        templateId: String,
        category: InsightCategory,
        params: Map<String, String>
    ): InsightCard {
        val start = LocalDate.of(2026, 5, 1)
        return InsightCard(
            id = InsightCard.makeId(templateId, start),
            templateId = templateId,
            category = category,
            windowStart = start,
            windowEnd = start.plusDays(6),
            involvedTypes = listOf(InsightDataType.ANXIETY),
            params = params
        )
    }

    @Test
    fun `共现卡渲染文案来自模板且带和医生聊聊出口`() {
        val rendered = InsightPresentation.render(
            listOf(card("cooccurrence.sleep_anxiety", InsightCategory.COOCCURRENCE, mapOf("nights" to "3")))
        )
        assertEquals(1, rendered.size)
        val r = rendered.first()
        assertEquals(InsightTemplates.render(
            card("cooccurrence.sleep_anxiety", InsightCategory.COOCCURRENCE, mapOf("nights" to "3"))
        ), r.text)
        assertTrue("共现卡必须带转介出口 (R7)", r.showDoctorExit)
        assertFalse("渲染文案不得含禁词 (R6)", InsightTemplates.containsBannedPhrase(r.text))
    }

    @Test
    fun `基线卡带转介出口而描述性卡不带`() {
        val baseline = InsightPresentation.render(
            listOf(card("baseline.busier_week", InsightCategory.BASELINE, mapOf("n" to "5")))
        ).first()
        assertTrue(baseline.showDoctorExit)

        val descriptive = InsightPresentation.render(
            listOf(card("descriptive.weekly_summary", InsightCategory.DESCRIPTIVE, mapOf("n" to "2", "h" to "7.0", "m" to "1")))
        ).first()
        assertFalse("描述性卡无须转介出口", descriptive.showDoctorExit)
    }

    @Test
    fun `未知模板的卡被跳过不显示raw templateId`() {
        val rendered = InsightPresentation.render(
            listOf(card("unknown.template", InsightCategory.DESCRIPTIVE, emptyMap()))
        )
        assertTrue("缺模板的卡必须跳过", rendered.isEmpty())
    }

    private fun episodeAt(date: LocalDate): AnxietyEpisode =
        AnxietyEpisode(
            id = UUID.randomUUID(),
            startTime = date.atStartOfDay(zone).toInstant().plusSeconds(3600),
            createdAt = Instant.now(),
            updatedAt = Instant.now()
        )

    @Test
    fun `月度回顾本月比上月少时给出减少文案`() {
        val today = LocalDate.of(2026, 5, 20)
        // 本月 5 月 1 次，上月 4 月 3 次。
        val episodes = listOf(
            episodeAt(LocalDate.of(2026, 5, 10)),
            episodeAt(LocalDate.of(2026, 4, 5)),
            episodeAt(LocalDate.of(2026, 4, 15)),
            episodeAt(LocalDate.of(2026, 4, 25))
        )
        val text = InsightPresentation.monthlyReviewText(episodes, today, zone)
        assertEquals("这个月你记录的发作（1 次），比上个月少了 2 次。", text)
        assertFalse(InsightTemplates.containsBannedPhrase(text!!))
    }

    @Test
    fun `月度回顾本月与上月都为空时返回null不硬凑`() {
        val today = LocalDate.of(2026, 5, 20)
        assertNull(InsightPresentation.monthlyReviewText(emptyList(), today, zone))
    }

    @Test
    fun `月度回顾相等时给出持平文案`() {
        assertEquals(
            "这个月你记录的发作（2 次），和上个月一样。",
            InsightPresentation.monthlyReviewText(thisMonthCount = 2, lastMonthCount = 2)
        )
    }
}
