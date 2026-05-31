package com.shennaitong.carecockpit.core

import java.time.LocalDate
import java.time.ZoneId

// 对应 iOS Core/DateRange.swift。趋势与报告的时间窗口。
enum class DateRange(val days: Int) {
    LAST7(7),
    LAST14(14),
    LAST30(30);

    val id: String get() = name.lowercase()

    val title: String
        get() = when (this) {
            LAST7 -> "最近 7 天"
            LAST14 -> "最近 14 天"
            LAST30 -> "最近 30 天"
        }

    // 起始日 = 今天往前推 (days - 1) 天的零点（含今天，共 days 天）。
    // iOS 用 Calendar.startOfDay；这里用 LocalDate + 系统时区，语义等价。
    fun startDate(now: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): LocalDate {
        return now.minusDays((days - 1).toLong())
    }

    companion object {
        val entriesList: List<DateRange> = entries.toList()
    }
}
