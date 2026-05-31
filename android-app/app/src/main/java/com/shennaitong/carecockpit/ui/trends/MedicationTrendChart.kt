package com.shennaitong.carecockpit.ui.trends

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.domain.service.MedicationTrendPoint
import com.shennaitong.carecockpit.ui.components.EmptyStateView

/**
 * 用药记录趋势，对应 iOS MedicationTrendChart。
 * 两条折线：用药次数 + 平均镇静（y 轴 0..10）。
 */
@Composable
fun MedicationTrendChart(
    points: List<MedicationTrendPoint>,
    modifier: Modifier = Modifier
) {
    val axisLabels = points.map { it.date }.toAxisLabels()
    // 全部为 0 视为无数据（对应 iOS allSatisfy count == 0 && averageSedation == 0）。
    val isEmpty = points.all { it.count == 0 && it.averageSedation == 0.0 }

    TrendCard(
        title = "用药记录趋势",
        explanation = "只显示按日记录次数和镇静程度，不提供任何用药调整建议。",
        modifier = modifier
    ) {
        if (isEmpty) {
            EmptyStateView(
                icon = Icons.Filled.Medication,
                title = "暂无用药记录数据",
                message = "记录后，这里会显示每日用药次数和镇静程度。"
            )
        } else {
            val series = listOf(
                ChartSeries("用药次数", TrendChartColors.series[0], points.map { it.count.toDouble() }),
                ChartSeries("平均镇静", TrendChartColors.series[1], points.map { it.averageSedation })
            )
            TrendLineChart(
                series = series,
                axisLabels = axisLabels,
                height = 210.dp,
                yMax = 10.0
            )
        }
    }
}
