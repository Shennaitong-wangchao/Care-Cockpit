package com.shennaitong.carecockpit.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// 对应 iOS Core/FileDateFormatter.swift。生成稳定的文件名时间戳（固定使用系统时区与 POSIX 风格格式）。
object FileDateFormatter {
    private val fileStampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm", Locale.US)
    private val dayStampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun fileStamp(from: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        fileStampFormatter.format(from.atZone(zone))

    fun dayStamp(from: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        dayStampFormatter.format(from.atZone(zone))
}
