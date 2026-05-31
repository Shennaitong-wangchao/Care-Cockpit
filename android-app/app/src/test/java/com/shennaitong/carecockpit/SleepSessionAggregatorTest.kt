package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 迁移自 iOS SleepSessionAggregatorTests.swift。
 * 被测：domain.service.SleepSessionAggregator 的归日 / 统计逻辑。
 *
 * 时区说明：iOS 用 Calendar.startOfDay（默认时区）做归日；Kotlin 版的 attributionDate/sessions
 * 接收显式 ZoneId。这里固定用 UTC，让「跨午夜归日」「午夜整点边界」不受运行机器时区影响，结果可复现。
 */
class SleepSessionAggregatorTest {

    // 对应 iOS 的 now = Date(timeIntervalSince1970: 1_700_000_000)，即 2023-11-14T22:13:20Z。
    private val zone: ZoneId = ZoneOffset.UTC
    private val now: Instant = Instant.ofEpochSecond(1_700_000_000)

    // 对应 iOS calendar.startOfDay(for: now)：now 所在日期的零点（UTC）。
    private val day: LocalDate = LocalDate.ofInstant(now, zone)
    private val dayStart: Instant = day.atStartOfDay(zone).toInstant()
    private val previousDay: LocalDate = day.minusDays(1)
    private val previousDayStart: Instant = previousDay.atStartOfDay(zone).toInstant()

    private fun hours(h: Long): Duration = Duration.ofHours(h)

    @Test
    fun attributionUsesWakeTime() {
        // 昨夜 23:00 入睡，今早 07:00 醒来——按醒来时间归到今天。
        val session = SleepSession(
            startTime = previousDayStart.plus(hours(23)),
            endTime = dayStart.plus(hours(7))
        )

        val attributed = SleepSessionAggregator.attributionDate(session, zone)
        assertEquals(day, attributed)
    }

    @Test
    fun attributionFallsBackToStartTimeWhenNoEndTime() {
        // 没有结束时间时回退到开始时间归日（今天 13:00）。
        val session = SleepSession(
            startTime = dayStart.plus(hours(13)),
            endTime = null
        )

        val attributed = SleepSessionAggregator.attributionDate(session, zone)
        assertEquals(day, attributed)
    }

    @Test
    fun sessionsOnDayPicksByWakeTime() {
        // 跨午夜睡眠（昨夜 23:00 -> 今早 07:00）归到今天；昨天的午睡（昨 14:00 -> 15:00）归到昨天。
        val crossMidnight = SleepSession(
            startTime = previousDayStart.plus(hours(23)),
            endTime = dayStart.plus(hours(7))
        )
        val earlierNap = SleepSession(
            startTime = previousDayStart.plus(hours(14)),
            endTime = previousDayStart.plus(hours(15))
        )

        val today = SleepSessionAggregator.sessions(
            on = day,
            from = listOf(crossMidnight, earlierNap),
            zone = zone
        )
        assertEquals(1, today.size)
        assertEquals(crossMidnight.id, today.first().id)
    }

    @Test
    fun totalAndDaytimeMinutes() {
        // 夜间睡眠 22:00 -> 次日 00:00 = 120 分钟；午睡 13:00 -> 13:40 = 40 分钟。
        val night = SleepSession(
            startTime = dayStart.plus(hours(22)),
            endTime = dayStart.plus(hours(24)),
            sleepType = "夜间睡眠"
        )
        val nap = SleepSession(
            startTime = dayStart.plus(hours(13)),
            endTime = dayStart.plus(hours(13)).plus(Duration.ofMinutes(40)),
            sleepType = "午睡"
        )

        assertEquals(160, SleepSessionAggregator.totalMinutes(listOf(night, nap)))
        // 仅白天类型计入 daytimeMinutes：午睡 40 分钟。
        assertEquals(40, SleepSessionAggregator.daytimeMinutes(listOf(night, nap)))
    }

    @Test
    fun latestPicksByWakeTime() {
        // latest 按醒来时间（endTime）取最晚的一条。
        val earlier = SleepSession(
            startTime = dayStart.plus(hours(13)),
            endTime = dayStart.plus(hours(14))
        )
        val later = SleepSession(
            startTime = dayStart.plus(hours(20)),
            endTime = dayStart.plus(hours(21))
        )

        assertEquals(later.id, SleepSessionAggregator.latest(listOf(earlier, later))?.id)
    }

    @Test
    fun durationIsDerivedFromEndTimeNotStoredField() {
        // 有 endTime 时，时长由 effectiveDurationMinutes 实时计算（1:00 -> 3:00 = 120 分钟），
        // 故意传入错误的存储值 999 应被忽略。
        val session = SleepSession(
            startTime = dayStart.plus(hours(1)),
            endTime = dayStart.plus(hours(3)),
            durationMinutes = 999 // 故意传错的存储值
        )

        // 设计差异说明：iOS 在 init 里就把 durationMinutes 置 nil；Kotlin 的 SleepSession 是普通
        // data class，归零逻辑改到了 SleepSessionFormViewModel 的保存路径，data class 本身原样保留 999。
        // 真正被保证的行为——「时长来自 endTime，而非存储字段」——由 effectiveDurationMinutes 体现：
        assertEquals(120, session.effectiveDurationMinutes)
    }

    @Test
    fun durationStoredOnlyWhenNoEndTime() {
        // 没有 endTime 时，使用用户填写的存储时长 45 分钟。
        val session = SleepSession(
            startTime = now,
            endTime = null,
            durationMinutes = 45
        )

        assertEquals(45, session.durationMinutes)
        assertEquals(45, session.effectiveDurationMinutes)
    }
}
