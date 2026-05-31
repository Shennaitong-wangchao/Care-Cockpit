package com.shennaitong.carecockpit.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.R
import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.insight.InsightCategory
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.components.MultiSelectChipGroup
import com.shennaitong.carecockpit.ui.trends.OverlayTimelineCard

/**
 * B 桶「给自己看」聚合页（对应 iOS Insights/Trends 自我洞察区）。
 * 从上到下：B1 叠合时间轴 + B6 标签筛选 -> B2 共现/基线洞察卡（带「和医生聊聊」出口）
 * -> B3 周览 -> B7 月度回顾 + 里程碑。
 * 所有展示文字来自 InsightTemplates（R5/R6），共现/基线卡带转介出口（R7）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightCardsScreen(
    onTalkToDoctor: () -> Unit = {},
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.insights_title)) }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.insights_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ---- B1 时间窗口选择 + 叠合时间轴 ----
            RangeSelector(range = state.range, onSelect = viewModel::selectRange)

            // B6 标签筛选（有标签时才显示）。
            if (state.allTags.isNotEmpty()) {
                TagFilterSection(
                    allTags = state.allTags,
                    selected = state.selectedTags,
                    onToggle = viewModel::toggleTag,
                    onClear = viewModel::clearTags
                )
            }

            state.timeline?.let { OverlayTimelineCard(timeline = it) }

            // ---- B2/B3/B5 洞察卡区（无卡片时整块不显示，不硬凑）----
            if (state.cards.isNotEmpty()) {
                Text(
                    stringResource(R.string.insights_section_header),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() }
                )
                state.cards.forEach { card ->
                    InsightCardItem(card = card, onTalkToDoctor = onTalkToDoctor)
                }
            }

            // ---- B7 月度回顾（纯计数）----
            state.monthlyReview?.let { review ->
                MonthlyReviewCard(text = review)
            }

            // 全空兜底：既无时间轴数据也无卡片时给空状态（R12 降级）。
            if (state.cards.isEmpty() && state.monthlyReview == null &&
                (state.timeline?.isEmpty != false)
            ) {
                EmptyStateView(
                    icon = Icons.Filled.Insights,
                    title = stringResource(R.string.insights_empty_title),
                    message = stringResource(R.string.insights_empty_message)
                )
            }
        }
    }
}

// PLACEHOLDER_COMPONENTS

// B1 时间窗口分段选择器（7/14/30），复用趋势页范式。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeSelector(range: DateRange, onSelect: (DateRange) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        DateRange.entriesList.forEachIndexed { index, item ->
            SegmentedButton(
                selected = item == range,
                onClick = { onSelect(item) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = DateRange.entriesList.size)
            ) {
                Text(item.title)
            }
        }
    }
}

// B6 标签筛选区：复用 MultiSelectChipGroup，OR 语义，可一键清除。
@Composable
private fun TagFilterSection(
    allTags: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.insights_filter_by_tag), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (selected.isNotEmpty()) {
                TextButton(onClick = onClear) { Text(stringResource(R.string.insights_clear_filter)) }
            }
        }
        MultiSelectChipGroup(
            options = allTags,
            selected = selected,
            onToggle = onToggle
        )
    }
}

// B2/B3/B5 单张洞察卡：模板渲染文案 + 共现/基线卡的「和医生聊聊」出口（R7）。
@Composable
private fun InsightCardItem(
    card: InsightPresentation.RenderedCard,
    onTalkToDoctor: () -> Unit
) {
    val container = when (card.category) {
        InsightCategory.COOCCURRENCE -> MaterialTheme.colorScheme.tertiaryContainer
        InsightCategory.BASELINE -> MaterialTheme.colorScheme.secondaryContainer
        InsightCategory.DESCRIPTIVE -> MaterialTheme.colorScheme.surfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // text 已是模板渲染后的最终文案，直接显示（绝不再拼接其它措辞，守 R5/R6）。
            Text(text = card.text, style = MaterialTheme.typography.bodyLarge)
            if (card.showDoctorExit) {
                // R7：共现/基线卡必须带醒目转介出口。无障碍：图标不参与朗读，文字即按钮名。
                TextButton(onClick = onTalkToDoctor) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                    Text("  " + stringResource(R.string.insights_talk_to_doctor), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// B7 月度回顾卡（纯计数，非评判）。
@Composable
private fun MonthlyReviewCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(stringResource(R.string.insights_this_month), style = MaterialTheme.typography.titleSmall)
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
