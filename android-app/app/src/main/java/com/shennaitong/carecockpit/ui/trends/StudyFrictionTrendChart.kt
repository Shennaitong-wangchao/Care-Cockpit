package com.shennaitong.carecockpit.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.domain.service.StudyFrictionTrendPoint
import com.shennaitong.carecockpit.ui.components.EmptyStateView

/**
 * 学习启动摩擦趋势，对应 iOS StudyFrictionTrendChart。
 * 柱状：每日启动困难记录次数；下方列出高频摩擦标签 Top 3。
 */
@Composable
fun StudyFrictionTrendChart(
    points: List<StudyFrictionTrendPoint>,
    topFrictionTypes: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    val axisLabels = points.map { it.date }.toAxisLabels()
    // 所有天次数为 0 且无高频标签视为无数据（对应 iOS allSatisfy count == 0 && topFrictionTypes.isEmpty）。
    val isEmpty = points.all { it.count == 0 } && topFrictionTypes.isEmpty()

    TrendCard(
        title = "学习启动摩擦趋势",
        explanation = "显示每日启动困难记录次数和常见摩擦标签，帮助复盘启动卡点。",
        modifier = modifier
    ) {
        if (isEmpty) {
            EmptyStateView(
                icon = Icons.Filled.EditNote,
                title = "暂无启动摩擦数据",
                message = "记录后，这里会显示每日次数和高频标签。"
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // 每日次数柱状（对应 iOS .purple.opacity(0.65)，自适应上界）。
                val series = listOf(
                    ChartSeries("次数", TrendChartColors.purpleBar, points.map { it.count.toDouble() })
                )
                TrendBarChart(
                    series = series,
                    axisLabels = axisLabels,
                    height = 170.dp
                )

                if (topFrictionTypes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "高频摩擦 Top 3",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        topFrictionTypes.forEach { (name, count) ->
                            Text(
                                text = "$name：$count 次",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
