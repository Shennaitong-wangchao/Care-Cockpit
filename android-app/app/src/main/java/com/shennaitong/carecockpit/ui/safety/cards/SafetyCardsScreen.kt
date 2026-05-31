package com.shennaitong.carecockpit.ui.safety.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle

/**
 * 安全计划多卡片编辑页（服务 D5）。每张卡独立编辑：标题 / 正文 / 触发场景标签。
 * 失焦即保存（onValueChange 内即时写回 VM，VM upsert）。可新增、可删除。
 * 首次进入会自动迁移旧单一安全计划（在 ViewModel 里完成）。对应 iOS SafetyPlanView 多卡片增强。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyCardsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SafetyCardsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("安全计划") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::addCard) {
                Icon(Icons.Filled.Add, contentDescription = "新增安全卡")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
        ) {
            item {
                SafetyBanner(
                    text = "安全计划是你提前写给自己的应急信息卡，不是医疗建议。可以按触发场景分成多张卡。",
                    style = SafetyBannerStyle.NOTICE
                )
            }
            items(state.cards, key = { it.id }) { card ->
                SafetyCardEditor(
                    card = card,
                    onSave = { title, content, tags ->
                        viewModel.updateCard(card, title, content, tags)
                    },
                    onDelete = { viewModel.deleteCard(card) }
                )
            }
            if (!state.isLoading && state.cards.isEmpty()) {
                item {
                    Text(
                        text = "还没有安全卡。点右下角加一张，比如「考试前怎么稳住」「睡不着时做什么」。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            }
        }
    }
}

// 单张安全卡的内联编辑器。本地保存标题/正文/标签的编辑态，onValueChange 即时回写 VM。
@Composable
private fun SafetyCardEditor(
    card: SafetyCard,
    onSave: (title: String, content: String, triggerTags: List<String>) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "安全卡",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除这张卡")
                }
            }
            OutlinedTextField(
                value = card.title,
                onValueChange = { onSave(it, card.content, card.triggerTags) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("标题") },
                singleLine = true
            )
            OutlinedTextField(
                value = card.content,
                onValueChange = { onSave(card.title, it, card.triggerTags) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("内容") },
                minLines = 2,
                maxLines = 8
            )
            // 触发场景标签：逗号/空格分隔的自由文本，不预设语义（B6 同款约定）。
            OutlinedTextField(
                value = card.triggerTags.joinToString(" "),
                onValueChange = { raw ->
                    val tags = raw.split(' ', '，', ',').map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(card.title, card.content, tags)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("触发场景（空格分隔，如 考试前 睡不着）") },
                singleLine = true
            )
        }
    }
}
