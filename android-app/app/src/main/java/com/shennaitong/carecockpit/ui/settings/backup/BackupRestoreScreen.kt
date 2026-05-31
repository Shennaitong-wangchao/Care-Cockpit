package com.shennaitong.carecockpit.ui.settings.backup

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.data.backup.BackupImportMode
import com.shennaitong.carecockpit.privacy.BiometricAuthenticator

/**
 * 数据备份与恢复区块，对应 iOS BackupRestoreView（嵌在设置页 Section 内）。
 * 自上而下：隐私提示 → 导出完整备份 →（已生成时）分享备份文件 → 从备份导入 →（有状态时）底部状态文案。
 * 导入选 .json 用 GetContent；选中后交给 ViewModel 解码并预检，命中后弹出导入预检页 [ImportPreviewScreen]。
 */
@Composable
fun BackupRestoreScreen(
    viewModel: BackupViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // 设备是否可用任意凭据验证：决定导入时能否打开应用锁（对应 iOS canUseDeviceAuthentication）。
    val allowAppLock = (context as? FragmentActivity)?.let { BiometricAuthenticator.canAuthenticate(it) } ?: false

    // 选取 .json 文件，对应 iOS fileImporter(allowedContentTypes: [.json])。
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        // 用户取消时 uri 为 null（对应 iOS result 无 url 时直接 return）。
        uri?.let { viewModel.loadBackup(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 区块标题，对应 iOS Section header "数据备份与恢复"。
        Text(
            text = "数据备份与恢复",
            style = MaterialTheme.typography.titleMedium
        )

        // 隐私提示，逐字对应 iOS AppConstants.backupPrivacyNotice。
        Text(
            text = AppConstants.BACKUP_PRIVACY_NOTICE,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 导出完整备份，对应 iOS Button "导出完整备份"。
        OutlinedButton(onClick = viewModel::exportBackup, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Text(text = "导出完整备份", modifier = Modifier.padding(start = 8.dp))
        }

        // 生成成功后才出现：分享备份文件，对应 iOS if let backupFileURL { ShareLink }。
        if (state.backupFile != null) {
            OutlinedButton(
                onClick = {
                    viewModel.buildShareBackupIntent()?.let {
                        context.startActivity(Intent.createChooser(it, "分享备份文件"))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.IosShare, contentDescription = null)
                Text(text = "分享备份文件", modifier = Modifier.padding(start = 8.dp))
            }
        }

        // 从备份导入，对应 iOS Button "从备份导入" → fileImporter。仅接受 JSON。
        OutlinedButton(
            onClick = { importLauncher.launch("application/json") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
            Text(text = "从备份导入", modifier = Modifier.padding(start = 8.dp))
        }

        // 底部状态文案，对应 iOS if let statusMessage。
        state.statusMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // 导入预检页，对应 iOS .sheet(isPresented: showingImportPreview)。
    state.preview?.let { preview ->
        ImportPreviewScreen(
            backup = preview.backup,
            preflight = preview.preflight,
            onCancel = viewModel::dismissPreview,
            onMergeImport = { viewModel.applyBackup(BackupImportMode.MERGE, allowAppLock) },
            onReplaceImport = { viewModel.applyBackup(BackupImportMode.REPLACE, allowAppLock) }
        )
    }

    // 备份处理失败弹窗，逐字对应 iOS alert("备份处理失败")。
    state.errorMessage?.let { message ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("备份处理失败") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("知道了") }
            }
        )
    }
}
