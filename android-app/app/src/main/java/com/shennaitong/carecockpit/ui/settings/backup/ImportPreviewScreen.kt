package com.shennaitong.carecockpit.ui.settings.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.data.backup.BackupImportPreflight
import com.shennaitong.carecockpit.data.backup.CareCockpitBackupDTO
import com.shennaitong.carecockpit.ui.util.DateUiFormatter

/**
 * 导入预检页，对应 iOS ImportPreviewView。
 * 以全屏对话框承载（对应 iOS .sheet 里的 NavigationStack + Form）：顶部导航栏带「取消」，
 * 内容自上而下为信任提示 → 备份信息 → 记录数量 → 合并/替换导入按钮 + 说明。
 * 「替换导入」点击后弹出二次确认（对应 iOS showingReplaceConfirmation alert），确认才真正替换。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportPreviewScreen(
    backup: CareCockpitBackupDTO,
    preflight: BackupImportPreflight,
    onCancel: () -> Unit,
    onMergeImport: () -> Unit,
    onReplaceImport: () -> Unit
) {
    // 替换导入二次确认弹窗的开关，对应 iOS @State showingReplaceConfirmation。
    var showingReplaceConfirmation by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("导入预览") },
                    // 取消动作，对应 iOS ToolbarItem(.cancellationAction) "取消"。
                    navigationIcon = {
                        TextButton(onClick = onCancel) { Text("取消") }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 信任提示，逐字对应 iOS（拼接 backupPrivacyNotice）。
                Text(
                    text = "导入前确认一下，这个备份文件是你信任的。${AppConstants.BACKUP_PRIVACY_NOTICE}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 备份信息分组，对应 iOS Section("备份信息")。
                BackupSection(title = "备份信息") {
                    LabeledRow("应用", preflight.metadata.appName)
                    LabeledRow("备份版本", "${preflight.metadata.backupVersion}")
                    LabeledRow("Schema", "${preflight.metadata.schemaVersion}")
                    // 导出时间用 DateUiFormatter.dateTime（对应 iOS abbreviated 日期 + shortened 时间）。
                    LabeledRow("导出时间", DateUiFormatter.dateTime(preflight.metadata.exportedAt))
                    preflight.metadata.appBuildVersion?.let { LabeledRow("Build", it) }
                    preflight.metadata.deviceName?.let { LabeledRow("设备", it) }
                }

                // 记录数量分组，对应 iOS Section("记录数量")。
                BackupSection(title = "记录数量") {
                    LabeledRow("今日状态", "${preflight.recordCounts.dailyCheckIns} 条")
                    LabeledRow("焦虑发作", "${preflight.recordCounts.anxietyEpisodes} 条")
                    LabeledRow("用药记录", "${preflight.recordCounts.medicationLogs} 条")
                    LabeledRow("启动困难", "${preflight.recordCounts.studyFrictionLogs} 条")
                    LabeledRow("睡眠记录", "${preflight.recordCounts.sleepSessions} 条")
                    LabeledRow("我的药", "${preflight.recordCounts.medicationItems} 种")
                    LabeledRow("包含设置", if (preflight.hasSettings) "是" else "否")
                    LabeledRow("包含示例数据", if (preflight.hasSampleData) "是" else "否")
                    LabeledRow("可能重复", "${preflight.totalPotentialDuplicates} 条")
                    // 版本过高提示，逐字对应 iOS。
                    if (preflight.isUnsupportedVersion) {
                        Text(
                            text = "这个备份版本暂不支持导入。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // 导入动作区，对应 iOS 末尾 Section + footer 说明。
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 合并导入，对应 iOS Button "合并导入"。
                    Button(onClick = onMergeImport, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                        Text(text = "合并导入", modifier = Modifier.padding(start = 8.dp))
                    }
                    // 替换导入（destructive）：先弹二次确认，对应 iOS Button(role: .destructive)。
                    OutlinedButton(
                        onClick = { showingReplaceConfirmation = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Filled.Autorenew, contentDescription = null)
                        Text(text = "替换导入", modifier = Modifier.padding(start = 8.dp))
                    }
                    // 说明文案，逐字对应 iOS footer。
                    Text(
                        text = "合并导入会保留你现在的数据，只加上备份里没有的记录。替换导入会先清空现在的数据，再导入备份。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // 替换导入二次确认弹窗，逐字对应 iOS alert("确认替换导入？")。
    if (showingReplaceConfirmation) {
        AlertDialog(
            onDismissRequest = { showingReplaceConfirmation = false },
            title = { Text("确认替换导入？") },
            text = { Text("这会删掉现在的所有记录，再导入备份。删了就回不来了。") },
            confirmButton = {
                // 「删除并导入」destructive 确认。
                TextButton(
                    onClick = {
                        showingReplaceConfirmation = false
                        onReplaceImport()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("删除并导入") }
            },
            dismissButton = {
                TextButton(onClick = { showingReplaceConfirmation = false }) { Text("取消") }
            }
        )
    }
}

// 分组容器：标题 + 内容，模拟 iOS Form 的 Section（标题 + 分隔的内容块）。
@Composable
private fun BackupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

// 标签行：左标题 + 右值，对应 iOS LabeledContent。
@Composable
private fun LabeledRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
