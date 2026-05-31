package com.shennaitong.carecockpit.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.service.TrendSummary

/**
 * 趋势页，对应 iOS TrendsView。
 * 顶部时间窗口分段选择器（7/14/30），下方滚动列出五个趋势图表卡片。
 * 数据来自 TrendsViewModel 合并仓库流后调 TrendAggregator.aggregate(...)。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(
    viewModel: TrendsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            // 对应 iOS navigationTitle("趋势")。
            TopAppBar(title = { Text("趋势") })
        }
    ) { padding ->
        TrendsContent(
            range = state.range,
            summary = state.summary,
            onSelectRange = viewModel::selectRange,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

/**
 * 无状态内容区，便于预览。
 * summary 为空时只显示引导语与时间窗口选择器；非空时渲染五个图表卡片。
 */
@Composable
fun TrendsContent(
    range: DateRange,
    summary: TrendSummary?,
    onSelectRange: (DateRange) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 时间窗口分段选择器（对应 iOS 外层注入的 DateRange 切换）。
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            DateRange.entriesList.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = item == range,
                    onClick = { onSelectRange(item) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = DateRange.entriesList.size
                    )
                ) {
                    Text(item.title)
                }
            }
        }

        // 引导语，逐字保留 iOS 原文。
        Text(
            text = "下面的趋势只根据你的个人记录生成，方便复诊时沟通和观察自己。如果记录不够多，趋势可能不太稳定。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (summary != null) {
            // 顺序与 iOS TrendsView 一致。
            DailyScoreTrendChart(points = summary.dailyScores)
            SleepTrendChart(points = summary.sleep)
            AnxietyEpisodeTrendChart(points = summary.episodes)
            MedicationTrendChart(points = summary.medications)
            StudyFrictionTrendChart(
                points = summary.studyFrictions,
                topFrictionTypes = summary.topFrictionTypes
            )
        }
    }
}
