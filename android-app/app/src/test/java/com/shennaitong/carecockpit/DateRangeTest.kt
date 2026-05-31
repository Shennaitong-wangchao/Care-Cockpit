package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// 迁移自 iOS CareCockpitTests/DateRangeTests.swift。
// 被测：core.DateRange。iOS 用 Date + Calendar，这里用 LocalDate（startDate 返回 LocalDate）。
// iOS 原始 now = Date(timeIntervalSince1970: 1_700_000_000) 即 2023-11-14（UTC）。
// 由于 startDate 仅做 minusDays，具体日期不影响天数差，这里固定一个 LocalDate 即可。
class DateRangeTest {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val now: LocalDate = LocalDate.of(2023, 11, 14)

    // 对应 testLast7StartDateIncludesTodayAndPreviousSixDays：含今天共 7 天，起始日距今 6 天。
    @Test
    fun testLast7StartDateIncludesTodayAndPreviousSixDays() {
        val start = DateRange.LAST7.startDate(now = now, zone = zone)
        val diff = ChronoUnit.DAYS.between(start, now)
        assertEquals(6L, diff)
    }

    // 对应 testLast14StartDateIncludesFourteenDays：含今天共 14 天，起始日距今 13 天。
    @Test
    fun testLast14StartDateIncludesFourteenDays() {
        val start = DateRange.LAST14.startDate(now = now, zone = zone)
        val diff = ChronoUnit.DAYS.between(start, now)
        assertEquals(13L, diff)
    }

    // 对应 testDateRangeTitlesAreChinese：标题逐字保留 iOS 原文。
    @Test
    fun testDateRangeTitlesAreChinese() {
        assertEquals("最近 7 天", DateRange.LAST7.title)
        assertEquals("最近 14 天", DateRange.LAST14.title)
        assertEquals("最近 30 天", DateRange.LAST30.title)
    }
}
