package com.shennaitong.carecockpit.ui.trends

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.domain.service.EpisodeTrendPoint
import com.shennaitong.carecockpit.ui.components.EmptyStateView

/**
 * 焦虑发作趋势，对应 iOS AnxietyEpisodeTrendChart。
 * 两条折线：每日次数 + 当天最高强度（y 轴 0..10）。
 */
@Composable
fun AnxietyEpisodeTrendChart(
    points: List<EpisodeTrendPoint>,
    modifier: Modifier = Modifier
) {
    val axisLabels = points.map { it.date }.toAxisLabels()
    // 全部为 0 视为无数据（对应 iOS allSatisfy count == 0 && maxIntensity == 0）。
    val isEmpty = points.all { it.count == 0 && it.maxIntensity == 0 }

    TrendCard(
        title = "焦虑发作趋势",
        explanation = "显示每日记录次数和当天记录到的最高强度，不代表诊断。",
        modifier = modifier
    ) {
        if (isEmpty) {
            EmptyStateView(
                icon = Icons.Filled.MonitorHeart,
                title = "暂无焦虑发作数据",
                message = "有记录后，这里会显示每日变化。"
            )
        } else {
            val series = listOf(
                ChartSeries("次数", TrendChartColors.series[0], points.map { it.count.toDouble() }),
                ChartSeries("最高强度", TrendChartColors.series[1], points.map { it.maxIntensity.toDouble() })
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
