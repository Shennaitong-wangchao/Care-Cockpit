package com.shennaitong.carecockpit.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.domain.service.SleepTrendPoint
import com.shennaitong.carecockpit.ui.components.EmptyStateView

/**
 * 睡眠趋势，对应 iOS SleepTrendChart。三段图：
 * 1) 每日总睡眠 / 白天睡眠柱状（小时）
 * 2) 睡眠片段数折线
 * 3) 平均睡眠质量 / 平均醒后精力折线（0..10）
 */
@Composable
fun SleepTrendChart(
    points: List<SleepTrendPoint>,
    modifier: Modifier = Modifier
) {
    val axisLabels = points.map { it.date }.toAxisLabels()
    // 所有天片段数为 0 视为无数据（对应 iOS allSatisfy sessionCount == 0）。
    val isEmpty = points.all { it.sessionCount == 0 }

    TrendCard(
        title = "睡眠趋势",
        explanation = "睡眠趋势仅基于个人记录，用于观察状态变化和复查沟通。记录不足时，趋势可能不稳定。",
        modifier = modifier
    ) {
        if (isEmpty) {
            EmptyStateView(
                icon = Icons.Filled.Bedtime,
                title = "暂无睡眠记录",
                message = "夜间睡眠、午睡和补觉都可以记在这里。"
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // 时长柱状：总睡眠 + 白天睡眠（小时，自适应上界）。
                val durationSeries = listOf(
                    ChartSeries("每日总睡眠", TrendChartColors.series[1], points.map { it.totalSleepHours }),
                    ChartSeries("白天睡眠", TrendChartColors.series[2], points.map { it.daytimeSleepHours })
                )
                TrendBarChart(
                    series = durationSeries,
                    axisLabels = axisLabels,
                    height = 180.dp
                )

                // 片段数折线（自适应上界）。
                val countSeries = listOf(
                    ChartSeries("片段数", TrendChartColors.series[0], points.map { it.sessionCount.toDouble() })
                )
                TrendLineChart(
                    series = countSeries,
                    axisLabels = axisLabels,
                    height = 120.dp
                )

                // 质量 / 精力折线（0..10）。
                val scoreSeries = listOf(
                    ChartSeries("平均睡眠质量", TrendChartColors.series[0], points.map { it.averageSleepQuality }),
                    ChartSeries("平均醒后精力", TrendChartColors.series[1], points.map { it.averageWakeEnergy })
                )
                TrendLineChart(
                    series = scoreSeries,
                    axisLabels = axisLabels,
                    height = 160.dp,
                    yMax = 10.0
                )
            }
        }
    }
}
