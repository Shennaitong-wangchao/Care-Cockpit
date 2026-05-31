package com.shennaitong.carecockpit.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// UI 层日期/时间显示工具。中文 locale，与 iOS 各 View 里的 DateFormatter 风格一致。
object DateUiFormatter {
    private val zone: ZoneId = ZoneId.systemDefault()
    private val zh = Locale.CHINA

    private val dateTime = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withLocale(zh)
    private val dateMedium = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(zh)
    private val dateShort = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(zh)
    private val timeShort = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(zh)

    fun dateTime(instant: Instant): String = dateTime.format(instant.atZone(zone))
    fun dateMedium(instant: Instant): String = dateMedium.format(instant.atZone(zone))
    fun dateShort(instant: Instant): String = dateShort.format(instant.atZone(zone))
    fun timeShort(instant: Instant): String = timeShort.format(instant.atZone(zone))
}
