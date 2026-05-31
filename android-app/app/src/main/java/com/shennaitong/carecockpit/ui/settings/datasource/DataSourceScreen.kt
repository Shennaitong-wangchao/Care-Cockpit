package com.shennaitong.carecockpit.ui.settings.datasource

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.core.AppConstants
import kotlin.math.roundToInt

/**
 * 数据源与权限中心（X2，契约 §2），对应 iOS DataSourceView。
 * 集中管理睡眠数据来源：手动/导入占比、健康接入开关（绑 healthDataConsent.sleep）+ 权限状态、
 * 立即同步、删除所有导入数据（二次确认，不碰手录）。文案守隐私边界，明示数据只存本机。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSourceScreen(
    onBack: () -> Unit,
    viewModel: DataSourceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val showConsentExplanation by viewModel.showConsentExplanation.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("数据来源") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item { PrivacySection() }
            item { BreakdownSection(state) }
            item {
                ConsentSection(
                    state = state,
                    onToggle = viewModel::onToggleSleepConsent
                )
            }
            item {
                SyncSection(
                    state = state,
                    onSyncNow = viewModel::syncNow
                )
            }
            item {
                DeleteSection(
                    importedCount = state.importedCount,
                    onDeleteConfirmed = viewModel::deleteAllImportedData
                )
            }
        }
    }

    // 同意流第 2 步：开启前一屏说明（读什么/存哪/不外传/可随时关）。
    if (showConsentExplanation) {
        AlertDialog(
            onDismissRequest = viewModel::cancelEnableSleepConsent,
            title = { Text("开启睡眠接入") },
            text = { Text(CONSENT_EXPLANATION) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmEnableSleepConsent) { Text("继续") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelEnableSleepConsent) { Text("取消") }
            }
        )
    }

    // 操作结果提示弹窗，展示后清除。
    state.message?.let { banner ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            title = { Text(banner.text) },
            confirmButton = {
                TextButton(onClick = viewModel::clearMessage) { Text("知道了") }
            }
        )
    }
}

// 同意流说明文案，与 iOS DataSourceView.consentExplanation 逐字一致。
private const val CONSENT_EXPLANATION =
    "开启后，App 会从系统健康读取你的睡眠时间段，自动整理成睡眠记录。\n\n这些数据只存在你这台设备上，不会写回健康库，也不会联网上传。你可以随时关闭，或在这里删掉已导入的数据。"

// __SECTIONS_ANCHOR__

// ---- Section「隐私」----
@Composable
private fun PrivacySection() {
    Section(header = "隐私") {
        Text(
            text = AppConstants.HEALTH_IMPORT_PRIVACY_NOTE,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---- Section「睡眠数据来源」：占比 ----
@Composable
private fun BreakdownSection(state: DataSourceUiState) {
    Section(header = "睡眠数据来源") {
        if (state.total == 0) {
            Footnote("还没有睡眠记录。手动记一笔，或开启睡眠接入后同步导入。")
        } else {
            LabeledRow(label = "手动记录", value = "${state.manualCount} 条")
            LabeledRow(label = "自动导入", value = "${state.importedCount} 条")
            SourceShareBar(fraction = state.importedFraction)
            Footnote("自动导入约占 ${(state.importedFraction * 100).roundToInt()}%。")
        }
    }
}

// ---- Section「睡眠接入」：开关 + 权限状态 ----
@Composable
private fun ConsentSection(
    state: DataSourceUiState,
    onToggle: (Boolean) -> Unit
) {
    Section(header = "睡眠接入") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "从系统健康读取睡眠", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = state.sleepConsentEnabled,
                onCheckedChange = onToggle,
                enabled = !state.isRequestingAuthorization
            )
        }
        LabeledRow(label = "系统授权状态", value = state.authStatusText)
        if (!state.isHealthAvailable) {
            Footnote(DataSourceViewModel.HEALTH_UNAVAILABLE_TEXT)
        }
        Footnote("开启后，App 只会读取系统里的睡眠数据并存到本机，绝不写回健康库，也不会上传到任何地方。随时可以关掉。")
    }
}

// ---- Section「同步」：立即同步 ----
@Composable
private fun SyncSection(
    state: DataSourceUiState,
    onSyncNow: () -> Unit
) {
    Section(header = "同步") {
        Button(
            onClick = onSyncNow,
            enabled = !state.isSyncing && state.sleepConsentEnabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("立即同步")
            }
        }
        Footnote("手动拉取一次系统里的新睡眠数据。和已有记录重叠时，以你手动记的为准。")
    }
}

// ---- Section「管理导入数据」：删除所有导入数据（二次确认）----
@Composable
private fun DeleteSection(
    importedCount: Int,
    onDeleteConfirmed: () -> Unit
) {
    var showConfirm by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Section(header = "管理导入数据") {
        TextButton(
            onClick = { showConfirm = true },
            enabled = importedCount > 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Text(text = "删除所有导入的睡眠数据", color = MaterialTheme.colorScheme.error)
            }
        }
        Footnote("只删除自动导入的睡眠数据，手动记录始终保留。")
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("删除所有导入的睡眠数据？") },
            text = { Text("只会删掉从系统健康导入的睡眠数据，你手动记的睡眠不受影响。删了可以再次同步导回来。") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    onDeleteConfirmed()
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("取消") }
            }
        )
    }
}

// __HELPERS_ANCHOR__

// 一个分组：标题 + 内容，与 SettingsScreen.SettingsSection 同款（模拟 iOS Form 的 Section）。
@Composable
private fun Section(
    header: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = header,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

// 二级说明小字，对应 iOS .font(.footnote).foregroundStyle(.secondary)。
@Composable
private fun Footnote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// 标签 + 值的一行，对应 iOS LabeledContent。
@Composable
private fun LabeledRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// 横向占比条：填充部分表示自动导入占比，对应 iOS SourceShareBar。
@Composable
private fun SourceShareBar(fraction: Float) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
