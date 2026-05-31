package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.service.TrendAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

// 迁移自 iOS CareCockpitTests/TrendAggregatorTests.swift。
// iOS 用 Date + Calendar；这里用固定 UTC 时区把同一个纪元秒（1_700_000_000）换算成 LocalDate，
// 保证归日边界与 iOS 完全一致。Kotlin 签名里 sleepSessions 在 range 之前且有默认值，
// 因此统一用具名参数调用 aggregate。
class TrendAggregatorTest {

    // 固定时区：与 iOS 测试的纪元秒对齐，消除时区歧义。
    private val zone: ZoneId = ZoneOffset.UTC

    // 对应 iOS now = Date(timeIntervalSince1970: 1_700_000_000)。
    private val nowInstant: Instant = Instant.ofEpochSecond(1_700_000_000)

    // 对应 iOS now（聚合用的「今天」），UTC 下为 2023-11-14。
    private val now = nowInstant.atZone(zone).toLocalDate()

    // 对应 iOS calendar.startOfDay(for: now)：今天零点的 Instant，便于按小时偏移构造记录。
    private val dayStart: Instant = now.atStartOfDay(zone).toInstant()

    // 在今天零点基础上加偏移小时数，对应 iOS day.addingTimeInterval(h * 3_600)。
    private fun atHours(hours: Long): Instant = dayStart.plusSeconds(hours * 3_600)

    // 在指定某天零点基础上加偏移小时数。
    private fun atHours(dayStartInstant: Instant, hours: Long): Instant =
        dayStartInstant.plusSeconds(hours * 3_600)

    @Test
    fun testEmptyDataDoesNotCrash() {
        val summary = TrendAggregator.aggregate(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        assertEquals(7, summary.dailyScores.size)
        assertTrue(summary.dailyScores.all { it.anxietyScore == null })
        assertTrue(summary.episodes.all { it.count == 0 })
        assertTrue(summary.medications.all { it.count == 0 })
    }

    @Test
    fun testDailyCheckInAggregatesByDayUsingLatestUpdate() {
        // 同一天两条 check-in，取 updatedAt 较新的一条。
        val older = DailyCheckIn(
            date = atHours(8),
            anxietyScore = 3,
            energyScore = 6,
            startupDifficulty = 4,
            updatedAt = atHours(9)
        )
        val newer = DailyCheckIn(
            date = atHours(10),
            anxietyScore = 8,
            energyScore = 2,
            startupDifficulty = 7,
            updatedAt = atHours(11)
        )

        val summary = TrendAggregator.aggregate(
            checkIns = listOf(older, newer),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        val point = summary.dailyScores.first { it.date == now }
        assertNotNull(point.anxietyScore)
        assertEquals(8.0, point.anxietyScore!!, 0.0001)
        assertEquals(2.0, point.energyScore!!, 0.0001)
        assertEquals(7.0, point.startupDifficulty!!, 0.0001)
    }

    @Test
    fun testAnxietyEpisodeCountAggregatesByDay() {
        val episodes = listOf(
            AnxietyEpisode(startTime = atHours(10), intensity = 4),
            AnxietyEpisode(startTime = atHours(12), intensity = 9)
        )

        val summary = TrendAggregator.aggregate(
            checkIns = emptyList(),
            episodes = episodes,
            medications = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        val point = summary.episodes.first { it.date == now }
        assertEquals(2, point.count)
        assertEquals(9, point.maxIntensity)
    }

    @Test
    fun testSleepTrendAggregatesDailyTotalSleepHours() {
        val sessions = listOf(
            SleepSession(startTime = atHours(1), endTime = atHours(3)),
            SleepSession(startTime = atHours(22), endTime = atHours(24))
        )

        val summary = TrendAggregator.aggregate(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            sleepSessions = sessions,
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        val point = summary.sleep.first { it.date == now }
        assertEquals(4.0, point.totalSleepHours, 0.0001)
        assertEquals(2, point.sessionCount)
    }

    @Test
    fun testSleepTrendAggregatesDaytimeSleepHours() {
        val sessions = listOf(
            SleepSession(startTime = atHours(13), endTime = atHours(14), sleepType = "午睡"),
            SleepSession(startTime = atHours(23), endTime = atHours(24), sleepType = "夜间睡眠")
        )

        val summary = TrendAggregator.aggregate(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            sleepSessions = sessions,
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        val point = summary.sleep.first { it.date == now }
        assertEquals(1.0, point.daytimeSleepHours, 0.0001)
    }

    @Test
    fun testDailySleepFallsBackToDailyCheckInWhenNoSleepSession() {
        val summary = TrendAggregator.aggregate(
            checkIns = listOf(DailyCheckIn(date = dayStart, sleepHours = 6.5)),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        val point = summary.dailyScores.first { it.date == now }
        assertNotNull(point.sleepHours)
        assertEquals(6.5, point.sleepHours!!, 0.0001)
    }

    @Test
    fun testCrossMidnightSleepIsAttributedToWakeDay() {
        val previousDay = now.minusDays(1)
        val previousDayStart = previousDay.atStartOfDay(zone).toInstant()
        // 昨夜 23:00 入睡、今早 07:00 醒来，应归入「今天」。
        val session = SleepSession(
            startTime = atHours(previousDayStart, 23),
            endTime = atHours(7)
        )

        val summary = TrendAggregator.aggregate(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            sleepSessions = listOf(session),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )

        val today = summary.sleep.first { it.date == now }
        val yesterday = summary.sleep.first { it.date == previousDay }
        assertEquals(8.0, today.totalSleepHours, 0.0001)
        assertEquals(1, today.sessionCount)
        assertEquals(0.0, yesterday.totalSleepHours, 0.0001)
        assertEquals(0, yesterday.sessionCount)
    }

    @Test
    fun testTopThreeCountsAndSorts() {
        val result = TrendAggregator.topThree(
            listOf("任务太大", "身体困", "任务太大", "手机分心", "身体困", "任务太大", "")
        )

        assertEquals(3, result.size)
        assertEquals("任务太大", result[0].first)
        assertEquals(3, result[0].second)
        assertEquals("身体困", result[1].first)
        assertEquals(2, result[1].second)
    }
}
