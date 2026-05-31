package com.shennaitong.carecockpit.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ============================================================================
// 趋势图表通用基件：Android 无官方 Swift Charts 等价物，这里用 Compose Canvas
// 手绘简洁折线 / 柱状图，不引第三方图表库。各 *Chart.kt 复用以下基件。
// ============================================================================

// 单条数据序列：name 用于图例，values 与 x 轴标签一一对应，
// null 表示该日无数据（折线在此断开，柱状图跳过）。
data class ChartSeries(
    val name: String,
    val color: Color,
    val values: List<Double?>
)

// 趋势图固定配色（对应 iOS Swift Charts 的自动分类配色），保证多序列可区分。
object TrendChartColors {
    val series: List<Color> = listOf(
        Color(0xFF2E7D32), // 绿
        Color(0xFF1565C0), // 蓝
        Color(0xFFEF6C00), // 橙
        Color(0xFF6A1B9A)  // 紫
    )
    val purpleBar = Color(0xFF8E24AA) // 学习摩擦柱状（对应 iOS .purple.opacity(0.65)）
    val blueBar = Color(0xFF1E88E5)   // 睡眠时长柱状（对应 iOS .blue.opacity(0.65)）
}

// x 轴日期标签格式（"月/日"），用于图表底部刻度。
private val axisDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")

// 把趋势点的日期序列转成 x 轴标签。
fun List<LocalDate>.toAxisLabels(): List<String> = map { it.format(axisDateFormatter) }

/**
 * 趋势卡片容器，对应 iOS TrendsView 里的 TrendCard：
 * 标题 + 说明文字 + 内容区，圆角卡片背景。
 */
@Composable
fun TrendCard(
    title: String,
    explanation: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

/**
 * 图例：每个序列一个小色块 + 名称（对应 Swift Charts 自动生成的 legend）。
 * 用 FlowRow 自动换行，避免序列多时溢出。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartLegend(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        series.forEach { item ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(item.color)
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// 图表内边距：给 y 轴刻度与 x 轴标签留白。
private val axisLeftPadding = 30.dp
private val axisBottomPadding = 18.dp

/**
 * 多序列折线图（带数据点圆点），对应 iOS LineMark + PointMark。
 * yMax 固定上界（如分数 0..10）；为 null 时按数据自适应。
 * 折线 + 圆点；values 中的 null 表示断点。
 */
@Composable
fun TrendLineChart(
    series: List<ChartSeries>,
    axisLabels: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 210.dp,
    yMax: Double? = null
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val upper = resolveUpperBound(yMax, series)
            val plot = plotRect()
            drawAxisAndGrid(plot, upper, gridColor, labelColor, textMeasurer, labelStyle)
            drawXAxisLabels(plot, axisLabels, textMeasurer, labelStyle)

            series.forEach { line ->
                val pointCount = line.values.size
                if (pointCount == 0) return@forEach
                // 计算各点屏幕坐标（null 处留空，折线断开）。
                val coords: List<Offset?> = line.values.mapIndexed { index, value ->
                    value?.let {
                        val x = plot.x(index, pointCount)
                        val y = plot.y(it, upper)
                        Offset(x, y)
                    }
                }
                // 连续非空段之间连线（相邻两点都有值才连）。
                for (i in 0 until coords.size - 1) {
                    val a = coords[i]
                    val b = coords[i + 1]
                    if (a != null && b != null) {
                        drawLine(
                            color = line.color,
                            start = a,
                            end = b,
                            strokeWidth = 2.5.dp.toPx()
                        )
                    }
                }
                // 数据点圆点。
                coords.filterNotNull().forEach { point ->
                    drawCircle(color = line.color, radius = 3.dp.toPx(), center = point)
                }
            }
        }
        if (series.size > 1) ChartLegend(series)
    }
}

/**
 * 柱状图，对应 iOS BarMark。支持单序列或多序列分组柱（同一 x 位置并排）。
 * yMax 固定上界；为 null 时按数据自适应。
 */
@Composable
fun TrendBarChart(
    series: List<ChartSeries>,
    axisLabels: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    yMax: Double? = null
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val upper = resolveUpperBound(yMax, series)
            val plot = plotRect()
            drawAxisAndGrid(plot, upper, gridColor, labelColor, textMeasurer, labelStyle)
            drawXAxisLabels(plot, axisLabels, textMeasurer, labelStyle)

            val groupCount = series.firstOrNull()?.values?.size ?: 0
            if (groupCount == 0) return@Canvas
            val seriesCount = series.size
            // 每个 x 槽位的宽度，组内多序列再均分，并留出间隙。
            val slotWidth = plot.width / groupCount
            val groupInset = slotWidth * 0.18f
            val groupWidth = slotWidth - groupInset * 2
            val barWidth = groupWidth / seriesCount

            for (slot in 0 until groupCount) {
                series.forEachIndexed { sIndex, bar ->
                    val value = bar.values.getOrNull(slot) ?: return@forEachIndexed
                    if (value <= 0.0) return@forEachIndexed
                    val left = plot.left + slot * slotWidth + groupInset + sIndex * barWidth
                    val top = plot.y(value, upper)
                    drawRect(
                        color = bar.color,
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(
                            width = barWidth * 0.9f,
                            height = plot.bottom - top
                        )
                    )
                }
            }
        }
        if (series.size > 1) ChartLegend(series)
    }
}

// ----------------------------------------------------------------------------
// Canvas 绘图辅助：坐标换算、坐标轴/网格、刻度标签。
// ----------------------------------------------------------------------------

// 绘图区矩形（已扣除轴留白）。封装 x/y 坐标换算，避免各图重复计算。
private class PlotRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    // 第 index 个点（共 count 个）的 x 坐标：均匀分布，端点贴边内缩半格，避免压轴。
    fun x(index: Int, count: Int): Float {
        if (count <= 1) return left + width / 2f
        val step = width / count
        return left + step / 2f + step * index
    }

    // 数值 value（上界 upper）对应的 y 坐标：值越大越靠上。
    fun y(value: Double, upper: Double): Float {
        if (upper <= 0.0) return bottom
        val ratio = (value / upper).coerceIn(0.0, 1.0)
        return (bottom - ratio * height).toFloat()
    }
}

// 由 Canvas 尺寸构造绘图区，预留左侧刻度与底部标签空间。
private fun DrawScope.plotRect(): PlotRect {
    val left = axisLeftPadding.toPx()
    val bottom = size.height - axisBottomPadding.toPx()
    return PlotRect(left = left, top = 4.dp.toPx(), right = size.width, bottom = bottom)
}

// 自适应上界：优先用固定 yMax；否则取所有序列最大值并上浮 10%，至少为 1。
private fun resolveUpperBound(yMax: Double?, series: List<ChartSeries>): Double {
    if (yMax != null) return yMax
    val maxValue = series.flatMap { it.values }.filterNotNull().maxOrNull() ?: 0.0
    if (maxValue <= 0.0) return 1.0
    return maxValue * 1.1
}

// 画 y 轴基准网格线（4 等分）和左侧刻度数字，以及 x 轴底线。
private fun DrawScope.drawAxisAndGrid(
    plot: PlotRect,
    upper: Double,
    gridColor: Color,
    labelColor: Color,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle
) {
    val divisions = 4
    for (i in 0..divisions) {
        val value = upper * (divisions - i) / divisions
        val y = plot.top + plot.height * i / divisions
        drawLine(
            color = gridColor,
            start = Offset(plot.left, y),
            end = Offset(plot.right, y),
            strokeWidth = 1f
        )
        // 刻度数字：整数直接显示，否则保留一位小数。
        val text = if (value == value.roundToInt().toDouble()) {
            value.roundToInt().toString()
        } else {
            String.format("%.1f", value)
        }
        val measured = textMeasurer.measure(AnnotatedString(text), labelStyle)
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                x = plot.left - measured.size.width - 4.dp.toPx(),
                y = y - measured.size.height / 2f
            )
        )
    }
}

// 画 x 轴日期标签：点多时稀疏抽样，避免重叠。
private fun DrawScope.drawXAxisLabels(
    plot: PlotRect,
    labels: List<String>,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle
) {
    if (labels.isEmpty()) return
    val count = labels.size
    // 控制标签数量在约 7 个以内，按步长抽样。
    val step = maxOf(1, Math.ceil(count / 7.0).toInt())
    val baseY = plot.bottom + 3.dp.toPx()
    for (index in labels.indices) {
        if (index % step != 0 && index != count - 1) continue
        val measured = textMeasurer.measure(AnnotatedString(labels[index]), labelStyle)
        val cx = plot.x(index, count)
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                x = (cx - measured.size.width / 2f).coerceIn(0f, plot.right - measured.size.width),
                y = baseY
            )
        )
    }
}




