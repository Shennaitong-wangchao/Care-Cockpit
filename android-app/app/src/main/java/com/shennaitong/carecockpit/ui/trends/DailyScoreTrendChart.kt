package com.shennaitong.carecockpit.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.domain.service.DailyTrendPoint
import com.shennaitong.carecockpit.ui.components.EmptyStateView

/**
 * 每日状态趋势，对应 iOS DailyScoreTrendChart。
 * 上：焦虑 / 精力 / 启动困难三条折线（0..10）；下：睡眠时长柱状（0..24）。
 */
@Composable
fun DailyScoreTrendChart(
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val axisLabels = points.map { it.date }.toAxisLabels()

    // 三个分数序列：null 表示当天无该项记录，折线断开。
    val scoreSeries = listOf(
        ChartSeries("焦虑", TrendChartColors.series[0], points.map { it.anxietyScore }),
        ChartSeries("精力", TrendChartColors.series[1], points.map { it.energyScore }),
        ChartSeries("启动困难", TrendChartColors.series[2], points.map { it.startupDifficulty })
    )
    // 任一分数序列存在非空值才显示折线（对应 iOS scorePoints.isEmpty 判断）。
    val hasScores = scoreSeries.any { s -> s.values.any { it != null } }
    val hasSleep = points.any { it.sleepHours != null }

    TrendCard(
        title = "每日状态趋势",
        explanation = "分数趋势仅基于你的记录，用于观察和复查沟通。",
        modifier = modifier
    ) {
        if (!hasScores && !hasSleep) {
            EmptyStateView(
                icon = Icons.Filled.ShowChart,
                title = "暂无每日状态数据",
                message = "记录几天后，这里会显示变化。"
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (hasScores) {
                    TrendLineChart(
                        series = scoreSeries,
                        axisLabels = axisLabels,
                        height = 210.dp,
                        yMax = 10.0
                    )
                }
                if (hasSleep) {
                    // 睡眠时长柱状（对应 iOS .blue.opacity(0.65)，y 轴 0..24）。
                    val sleepSeries = listOf(
                        ChartSeries("睡眠时长", TrendChartColors.blueBar, points.map { it.sleepHours })
                    )
                    TrendBarChart(
                        series = sleepSeries,
                        axisLabels = axisLabels,
                        height = 150.dp,
                        yMax = 24.0
                    )
                }
            }
        }
    }
}
