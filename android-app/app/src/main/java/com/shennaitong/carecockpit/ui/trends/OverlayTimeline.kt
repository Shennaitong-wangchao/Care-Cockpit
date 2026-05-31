package com.shennaitong.carecockpit.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import java.time.format.DateTimeFormatter

// ============================================================================
// B1 叠合时间轴：单一时间轴上叠放睡眠条 / 发作点 / 用药点 / 每日焦虑色带。
// 复用 TrendChartPrimitives 的自绘范式（Compose Canvas），不引第三方图表库。
// 纯展示、不连因果（契约 §B1）。数据来自 OverlayTimelineBuilder。
// ============================================================================

// 叠合层配色（与 TrendChartColors 协调，语义区分四类）。
private object OverlayColors {
    val sleepBar = Color(0xFF1E88E5)      // 睡眠时长条（蓝）
    val episodeDot = Color(0xFFD98324)    // 发作点（橙）
    val medicationDot = Color(0xFF3E8E5A) // 用药点（绿）
    // 焦虑色带：低分偏冷、高分偏暖，仅作视觉区分，不含评判（R8 评分不驱动行为）。
    fun anxietyBand(score: Int): Color {
        val t = (score.coerceIn(0, 10)) / 10f
        return Color(red = 0.20f + 0.65f * t, green = 0.55f - 0.25f * t, blue = 0.75f - 0.5f * t, alpha = 0.55f)
    }
}

private val overlayAxisFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")

/**
 * 叠合时间轴卡片。无数据时显示空状态（不硬凑，R12）。
 * 结构：标题 + 说明 + 自绘画布（焦虑色带背景 + 睡眠条 + 发作/用药点）+ 图例。
 */
@Composable
fun OverlayTimelineCard(
    timeline: OverlayTimelineBuilder.Timeline,
    modifier: Modifier = Modifier
) {
    TrendCard(
        title = "叠合时间轴",
        explanation = "把睡眠、发作、用药和每日状态放在同一条时间轴上一起看。只是把记录摆在一起，不代表谁影响了谁。",
        modifier = modifier
    ) {
        if (timeline.isEmpty) {
            EmptyStateView(
                icon = Icons.Filled.Timeline,
                title = "这段时间还没有记录",
                message = "多记几天，这里就会把不同记录叠在一起显示。"
            )
        } else {
            OverlayTimelineCanvas(timeline = timeline)
            OverlayLegend()
        }
    }
}

@Composable
private fun OverlayTimelineCanvas(timeline: OverlayTimelineBuilder.Timeline) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        val leftPad = 4.dp.toPx()
        val bottomPad = 18.dp.toPx()
        val topPad = 6.dp.toPx()
        val plotLeft = leftPad
        val plotRight = size.width
        val plotTop = topPad
        val plotBottom = size.height - bottomPad
        val plotWidth = plotRight - plotLeft
        val plotHeight = plotBottom - plotTop

        val count = timeline.days.size
        if (count == 0) return@Canvas
        val slot = plotWidth / count

        // 1) 焦虑每日色带（整列底色），按当日焦虑分着色；无 check-in 留空。
        timeline.days.forEachIndexed { index, day ->
            val score = day.anxietyScore ?: return@forEachIndexed
            val left = plotLeft + index * slot
            drawRect(
                color = OverlayColors.anxietyBand(score),
                topLeft = Offset(left, plotTop),
                size = Size(width = slot, height = plotHeight)
            )
        }

        // 2) 基线网格（顶/底两条），并画 x 轴日期标签（稀疏抽样避免重叠）。
        drawLine(gridColor, Offset(plotLeft, plotTop), Offset(plotRight, plotTop), strokeWidth = 1f)
        drawLine(gridColor, Offset(plotLeft, plotBottom), Offset(plotRight, plotBottom), strokeWidth = 1f)

        val step = maxOf(1, Math.ceil(count / 7.0).toInt())
        timeline.days.forEachIndexed { index, day ->
            if (index % step != 0 && index != count - 1) return@forEachIndexed
            val measured = textMeasurer.measure(
                AnnotatedString(day.date.format(overlayAxisFormatter)), labelStyle
            )
            val cx = plotLeft + slot / 2f + slot * index
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (cx - measured.size.width / 2f).coerceIn(0f, plotRight - measured.size.width),
                    y = plotBottom + 3.dp.toPx()
                )
            )
        }

        // 3) 睡眠时长条（从底部向上，按 sleepUpperHours 归一）。
        val barWidth = slot * 0.5f
        timeline.days.forEachIndexed { index, day ->
            if (day.sleepHours <= 0.0) return@forEachIndexed
            val ratio = (day.sleepHours / timeline.sleepUpperHours).coerceIn(0.0, 1.0)
            val barHeight = (ratio * plotHeight).toFloat()
            val left = plotLeft + slot / 2f + slot * index - barWidth / 2f
            drawRect(
                color = OverlayColors.sleepBar.copy(alpha = 0.7f),
                topLeft = Offset(left, plotBottom - barHeight),
                size = Size(width = barWidth, height = barHeight)
            )
        }

        // 4) 发作点（上排）/ 用药点（下排）：当天有则画一个圆点（计数>1 时点更大）。
        val episodeY = plotTop + plotHeight * 0.22f
        val medicationY = plotTop + plotHeight * 0.42f
        timeline.days.forEachIndexed { index, day ->
            val cx = plotLeft + slot / 2f + slot * index
            if (day.episodeCount > 0) {
                drawCircle(
                    color = OverlayColors.episodeDot,
                    radius = (3.5f + day.episodeCount).coerceAtMost(7f).dp.toPx(),
                    center = Offset(cx, episodeY)
                )
            }
            if (day.medicationCount > 0) {
                drawCircle(
                    color = OverlayColors.medicationDot,
                    radius = (3.5f + day.medicationCount).coerceAtMost(7f).dp.toPx(),
                    center = Offset(cx, medicationY)
                )
            }
        }
    }
}

// 图例：四类叠合元素的颜色说明。
@Composable
private fun OverlayLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LegendDot(OverlayColors.sleepBar, "睡眠时长")
        LegendDot(OverlayColors.episodeDot, "发作")
        LegendDot(OverlayColors.medicationDot, "用药")
        LegendDot(OverlayColors.anxietyBand(7), "焦虑色带")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
