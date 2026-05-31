package com.shennaitong.carecockpit.ui.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.privacy.BiometricAuthenticator
import com.shennaitong.carecockpit.sampledata.SampleDataService
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle
import com.shennaitong.carecockpit.ui.navigation.Routes
import kotlinx.coroutines.launch

/**
 * 设置主页，对应 iOS SettingsView。
 * 含：隐私说明、医疗安全横幅、安全计划入口、紧急信息编辑、隐私锁开关、本地提醒入口、
 * 备份与恢复入口、示例数据增删、清空全部数据、导出 JSON、迁移恢复提示。
 *
 * 各子页（安全计划/提醒/备份）通过 onNavigate 回调跳转，route 用 Routes 常量。
 * 隐私锁需要 FragmentActivity 判断设备是否可用验证，从 LocalContext 解析。
 */
@Composable
fun SettingsScreen(
    onNavigate: (route: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 设备不可用验证时的提示弹窗，对应 iOS showingAppLockUnavailable。
    var showAppLockUnavailable by remember { mutableStateOf(false) }

    SettingsContent(
        state = state,
        modifier = modifier,
        onNavigate = onNavigate,
        onEmergencyContactNameChange = viewModel::onEmergencyContactNameChange,
        onEmergencyContactPhoneChange = viewModel::onEmergencyContactPhoneChange,
        onDoctorNoteChange = viewModel::onDoctorNoteChange,
        onAppLockChange = { enabled ->
            // 仅在「开启」时校验设备能力（对应 iOS updateAppLock）；关闭直接写 false。
            if (enabled) {
                val activity = context.findFragmentActivity()
                val canUse = activity != null && BiometricAuthenticator.canAuthenticate(activity)
                if (!canUse) {
                    showAppLockUnavailable = true
                    return@SettingsContent
                }
            }
            viewModel.onAppLockChange(enabled)
        },
        onReloadSampleData = viewModel::reloadSampleData,
        onClearSampleData = viewModel::clearSampleData,
        onClearAllData = viewModel::clearAllData,
        onExportJson = {
            // 组装导出文本（IO）后拉起系统分享，对应 iOS ShareLink(item: exportText)。
            scope.launch {
                val intent = viewModel.buildExportShareIntent()
                context.startActivity(Intent.createChooser(intent, "导出全部数据为 JSON"))
            }
        }
    )

    // 「无法启用启动验证」提示弹窗，文案逐字对应 iOS。
    if (showAppLockUnavailable) {
        AlertDialog(
            onDismissRequest = { showAppLockUnavailable = false },
            title = { Text("无法启用启动验证") },
            text = { Text("这台设备还没设置 Face ID、Touch ID 或密码。设置好了之后就能开启了。") },
            confirmButton = {
                TextButton(onClick = { showAppLockUnavailable = false }) { Text("知道了") }
            }
        )
    }
}

// 从 Compose 的 Context 逐层解包出 FragmentActivity（BiometricAuthenticator 需要）。
private fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

// __CONTENT_ANCHOR__

/**
 * 设置主页无状态内容，便于预览与测试。各 Section 顺序逐一对照 iOS SettingsView.body 的 Form。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onNavigate: (route: String) -> Unit,
    onEmergencyContactNameChange: (String) -> Unit,
    onEmergencyContactPhoneChange: (String) -> Unit,
    onDoctorNoteChange: (String) -> Unit,
    onAppLockChange: (Boolean) -> Unit,
    onReloadSampleData: () -> Unit,
    onClearSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    onExportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 清空全部数据确认弹窗，对应 iOS showingClearConfirmation。
    var showClearConfirmation by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("设置") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // ---- 迁移恢复提示（仅在曾发生迁移恢复时显示）----
            // 对应 EntitlementStore.didRecoverFromMigration：旧库迁移失败被自动备份时提示用户。
            if (state.didRecoverFromMigration) {
                item {
                    val path = state.recoveredStorePath
                    val noticeText = if (path != null) {
                        "上次升级时检测到旧数据无法直接打开，已自动备份到安全位置，并为你新建了空数据库。旧备份路径：$path"
                    } else {
                        "上次升级时检测到旧数据无法直接打开，已自动备份到安全位置，并为你新建了空数据库。"
                    }
                    SafetyBanner(text = noticeText, style = SafetyBannerStyle.NOTICE)
                }
            }

            // ---- Section「隐私」----
            item {
                SettingsSection(header = "隐私") {
                    Text(
                        text = AppConstants.PRIVACY_NOTE,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NavigationRow(
                        title = "数据来源与权限",
                        onClick = { onNavigate(Routes.DATA_SOURCE) }
                    )
                    FootnoteText("查看睡眠数据的手动/导入占比，管理系统健康接入。")
                }
            }

            // ---- Section「医疗安全」----
            item {
                SettingsSection(header = "医疗安全") {
                    SafetyBanner(
                        text = "${AppConstants.MEDICAL_BOUNDARY_NOTICE} ${AppConstants.URGENT_HELP_NOTICE}",
                        style = SafetyBannerStyle.URGENT
                    )
                }
            }

            // ---- Section「安全计划」----
            item {
                SettingsSection(header = "安全计划") {
                    NavigationRow(
                        title = "查看与编辑安全计划",
                        onClick = { onNavigate(Routes.SAFETY_PLAN) }
                    )
                    FootnoteText("安全计划是你自定义的应急信息卡，只保存在本机。")
                }
            }

            // ---- Section「紧急信息」----
            item {
                SettingsSection(header = "紧急信息") {
                    OutlinedTextField(
                        value = state.emergencyContactName,
                        onValueChange = onEmergencyContactNameChange,
                        label = { Text("家属/紧急联系人姓名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state.emergencyContactPhone,
                        onValueChange = onEmergencyContactPhoneChange,
                        label = { Text("紧急联系人电话") },
                        singleLine = true,
                        // 对应 iOS .keyboardType(.phonePad)。
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state.doctorNote,
                        onValueChange = onDoctorNoteChange,
                        label = { Text("医生复查备注") },
                        // 对应 iOS axis: .vertical + lineLimit(2...5)，这里给多行高度。
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 80.dp)
                    )
                }
            }

            // ---- Section「隐私保护」：启动验证开关 ----
            item {
                SettingsSection(header = "隐私保护") {
                    ToggleRow(
                        title = "打开应用时需要验证",
                        checked = state.isAppLockEnabled,
                        onCheckedChange = onAppLockChange
                    )
                    FootnoteText("开启后，下次打开会调用系统的 Face ID、Touch ID 或设备密码来验证。这里不会保存你的任何生物识别信息。")
                }
            }

            // ---- Section「本地提醒」----
            item {
                SettingsSection(header = "本地提醒") {
                    NavigationRow(
                        title = "设置每日/每周/复查前提醒",
                        onClick = { onNavigate(Routes.REMINDER_SETTINGS) }
                    )
                    FootnoteText("提醒默认是关着的，不会提醒你吃药，也不会根据分数给你医疗建议。")
                }
            }

            // ---- Section「数据备份与恢复」入口（对应 iOS 内嵌的 BackupRestoreView）----
            item {
                SettingsSection(header = "数据备份与恢复") {
                    FootnoteText(AppConstants.BACKUP_PRIVACY_NOTICE)
                    NavigationRow(
                        title = "备份、分享与从备份导入",
                        onClick = { onNavigate(Routes.BACKUP_RESTORE) }
                    )
                }
            }

            // ---- Section「开发与演示」：示例数据增删 ----
            item {
                SettingsSection(header = "开发与演示") {
                    ActionRow(title = "添加示例数据", onClick = onReloadSampleData)
                    ActionRow(
                        title = "清除示例数据",
                        onClick = onClearSampleData,
                        tint = MaterialTheme.colorScheme.error
                    )
                    FootnoteText("示例数据会在备注中标记 ${SampleDataService.MARKER}，清除时只删除示例记录，不影响真实记录。")
                }
            }

            // ---- Section「数据」：导出 JSON + 清空全部数据 ----
            item {
                SettingsSection(header = "数据") {
                    ActionRow(title = "导出全部数据为 JSON", onClick = onExportJson)
                    ActionRow(
                        title = "清空全部数据",
                        onClick = { showClearConfirmation = true },
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    // 清空全部数据确认弹窗，文案逐字对应 iOS alert("确认清空全部数据？")。
    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("确认清空全部数据？") },
            text = { Text("这会删掉所有记录，还有紧急联系人和复查备注。删了就回不来了。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirmation = false
                    onClearAllData()
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text("取消") }
            }
        )
    }
}

// __HELPERS_ANCHOR__

// 一个分组：标题 + 内容，模拟 iOS Form 的 Section（header + 内部 spacing）。
@Composable
private fun SettingsSection(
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
private fun FootnoteText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// 可点击进子页的导航行（标题 + 右侧箭头），对应 iOS NavigationLink + Label。
@Composable
private fun NavigationRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// 触发动作的按钮行（无右侧箭头），对应 iOS Button + Label。tint 可设为 error 表示破坏性操作。
@Composable
private fun ActionRow(
    title: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, color = tint)
        }
    }
}

// 开关行（标题 + Switch），对应 iOS Toggle。
@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
