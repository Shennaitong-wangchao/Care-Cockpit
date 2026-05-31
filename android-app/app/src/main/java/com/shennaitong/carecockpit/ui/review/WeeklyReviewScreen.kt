package com.shennaitong.carecockpit.ui.review

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.domain.service.WeeklyReviewSummary

/**
 * 周回顾页，对应 iOS WeeklyReviewView。
 * 渲染 WeeklyReviewGenerator 生成的 markdown 文本与 top 列表，并支持分享文本。
 * 导航返回回调由上层注入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReviewScreen(
    onBack: () -> Unit,
    viewModel: WeeklyReviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                // 对应 iOS navigationTitle("周回顾")。
                title = { Text("周回顾") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        WeeklyReviewContent(
            summary = state.summary,
            onShare = {
                // 对应 iOS ShareLink(item: markdown)：拉起系统分享面板。
                viewModel.buildShareIntent()?.let { intent ->
                    context.startActivity(Intent.createChooser(intent, "分享周回顾文本"))
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

/**
 * 无状态内容区，便于预览。
 * summary 为空时只显示引导语；非空时渲染 markdown 正文、top 列表与分享按钮。
 */
@Composable
fun WeeklyReviewContent(
    summary: WeeklyReviewSummary?,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 顶部引导语，逐字对应 iOS 列表首行 secondary 文案。
        Text(
            text = "每周看一眼整体状态，不用天天盯着分数看。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // markdown 正文：以等宽字体整体呈现（对应 iOS ReportPreviewView 渲染 markdown 文本）。
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = summary?.markdown ?: "",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }

        // top 列表：触发因素 / 应对方式 / 卡顿类型（对应 WeeklyReviewSummary 的三组 topXxx）。
        summary?.let { s ->
            TopListSection(title = "最常见触发因素", items = s.topTriggers)
            TopListSection(title = "较常记录的应对方式", items = s.topCopingActions)
            TopListSection(title = "较常见的启动困难类型", items = s.topFrictionTypes)
        }

        // 分享按钮，对应 iOS ShareLink「分享周回顾文本」。
        OutlinedButton(
            onClick = onShare,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Share, contentDescription = null)
            Text(
                text = "分享周回顾文本",
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

// 单个 top 列表区块：标题 + "名称 ×次数" 列表，空列表时不渲染。
@Composable
private fun TopListSection(
    title: String,
    items: List<Pair<String, Int>>
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall
        )
        items.forEach { (name, count) ->
            Text(
                text = "$name ×$count",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
