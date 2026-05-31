package com.shennaitong.carecockpit.domain.service

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// ReportGenerator / WeeklyReviewGenerator 共用的格式化与统计工具。
// 对应 iOS 两个 generator 里各自的 private 静态方法（topItems/average/formatTop/日期格式器等），这里抽出去重。
internal object ReportFormatting {

    private val zhCN = Locale.CHINA

    // 对应 iOS dateFormatter：dateStyle = .medium, timeStyle = .none。
    val mediumDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(zhCN)

    // 对应 iOS dateTimeFormatter：dateStyle = .short, timeStyle = .short。
    val shortDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.SHORT).withLocale(zhCN)

    // 对应 iOS dateOnlyFormatter：dateStyle = .short, timeStyle = .none。
    val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(zhCN)

    fun format(formatter: DateTimeFormatter, instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        formatter.format(instant.atZone(zone))

    // 计数 + 排序 + 取前 limit。对应 iOS topItems。
    fun topItems(values: List<String>, limit: Int): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        for (value in values) {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) continue
            counts[trimmed] = (counts[trimmed] ?: 0) + 1
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { it.key to it.value }
    }

    fun countItems(values: List<String>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        for (value in values) {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) continue
            counts[trimmed] = (counts[trimmed] ?: 0) + 1
        }
        return counts
    }

    fun formatTop(values: List<Pair<String, Int>>): String {
        if (values.isEmpty()) return "暂无记录"
        return values.joinToString("、") { "${it.first}（${it.second} 次）" }
    }

    fun formatList(values: List<String>): String {
        val cleaned = values.map { it.trim() }.filter { it.isNotEmpty() }
        return if (cleaned.isEmpty()) "未记录" else cleaned.joinToString("、")
    }

    fun formatNumber(value: Double): String = String.format(Locale.US, "%.1f", value)

    @JvmName("averageInt")
    fun average(values: List<Int>): Double {
        if (values.isEmpty()) return 0.0
        return values.sum().toDouble() / values.size
    }

    @JvmName("averageDouble")
    fun average(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        return values.sum() / values.size
    }

    // 对应 iOS String.markdownCellFallback：空→「未记录」，并转义表格分隔符与换行。
    fun markdownCellFallback(value: String): String {
        val trimmed = value.trim()
        return if (trimmed.isEmpty()) {
            "未记录"
        } else {
            trimmed.replace("|", "/").replace("\n", " ")
        }
    }

    // 对应 iOS String.shortFallback：超过 40 字符截断加省略号。
    fun shortFallback(value: String): String {
        val v = markdownCellFallback(value)
        return if (v.length > 40) "${v.take(40)}..." else v
    }
}
