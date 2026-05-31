package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.ui.trends.OverlayTimelineBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * B1 叠合时间轴构建纯逻辑单测（契约 §B1：多类记录按天对齐到同一时间轴，纯聚合）。
 */
class OverlayTimelineBuilderTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 5, 31)

    private fun instantAt(date: LocalDate, hour: Int): Instant =
        date.atTime(hour, 0).atZone(zone).toInstant()

    @Test
    fun `窗口长度等于range天数且包含今天`() {
        val tl = OverlayTimelineBuilder.build(
            checkIns = emptyList(), episodes = emptyList(), medications = emptyList(),
            sleepSessions = emptyList(), range = DateRange.LAST7, now = today, zone = zone
        )
        assertEquals(7, tl.days.size)
        assertEquals(today.minusDays(6), tl.days.first().date)
        assertEquals(today, tl.days.last().date)
        assertTrue("无数据时 isEmpty", tl.isEmpty)
    }

    @Test
    fun `多类记录按当天对齐聚合`() {
        val day = today
        val checkIns = listOf(
            DailyCheckIn(date = instantAt(day, 8), anxietyScore = 7, updatedAt = instantAt(day, 8))
        )
        val episodes = listOf(
            AnxietyEpisode(startTime = instantAt(day, 9)),
            AnxietyEpisode(startTime = instantAt(day, 14))
        )
        val meds = listOf(MedicationLog(time = instantAt(day, 10)))
        // 一觉 6 小时归到今天。
        val sleep = listOf(
            SleepSession(startTime = instantAt(day, 0), endTime = instantAt(day, 6))
        )
        val tl = OverlayTimelineBuilder.build(
            checkIns = checkIns, episodes = episodes, medications = meds,
            sleepSessions = sleep, range = DateRange.LAST7, now = today, zone = zone
        )
        val last = tl.days.last()
        assertEquals(day, last.date)
        assertEquals(2, last.episodeCount)
        assertEquals(1, last.medicationCount)
        assertEquals(7, last.anxietyScore)
        assertEquals(6.0, last.sleepHours, 0.001)
        assertFalse(tl.isEmpty)
        assertTrue("睡眠上界至少覆盖最大值", tl.sleepUpperHours >= 6.0)
    }

    @Test
    fun `同日多条check-in取updatedAt最新`() {
        val day = today
        val checkIns = listOf(
            DailyCheckIn(date = instantAt(day, 8), anxietyScore = 3, updatedAt = instantAt(day, 8)),
            DailyCheckIn(date = instantAt(day, 20), anxietyScore = 9, updatedAt = instantAt(day, 20))
        )
        val tl = OverlayTimelineBuilder.build(
            checkIns = checkIns, episodes = emptyList(), medications = emptyList(),
            sleepSessions = emptyList(), range = DateRange.LAST7, now = today, zone = zone
        )
        assertEquals(9, tl.days.last().anxietyScore)
    }
}
