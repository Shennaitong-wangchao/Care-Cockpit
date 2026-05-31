package com.shennaitong.carecockpit.ui.safety

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 安全计划页，对应 iOS SafetyPlanView。
 * 编辑 9 个文本字段（紧急联系人 / 焦虑发作时 / 需要及时求助的情况），
 * 通过 SafetyPlanViewModel 存入 SafetyPlanStore；支持复制 / 分享导出文本。
 * 顶部「保存」对应 iOS confirmationAction；离开页面时兜底保存，对应 iOS onDisappear。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyPlanScreen(
    onBack: () -> Unit,
    viewModel: SafetyPlanViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // 离开页面时兜底保存，对应 iOS .onDisappear(perform: save)。
    DisposableSave(onSave = viewModel::save)

    Scaffold(
        topBar = {
            TopAppBar(
                // 对应 iOS navigationTitle("安全计划")。
                title = { Text("安全计划") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 保存按钮，对应 iOS confirmationAction：save() 后 dismiss()。
                    TextButton(onClick = {
                        viewModel.save()
                        onBack()
                    }) { Text("保存") }
                }
            )
        }
    ) { padding ->
        SafetyPlanContent(
            state = state,
            onEmergencyContactNameChange = viewModel::onEmergencyContactNameChange,
            onEmergencyContactPhoneChange = viewModel::onEmergencyContactPhoneChange,
            onDoctorOrHospitalNoteChange = viewModel::onDoctorOrHospitalNoteChange,
            onNeededHelpDuringAnxietyChange = viewModel::onNeededHelpDuringAnxietyChange,
            onHelpfulCalmingActionsChange = viewModel::onHelpfulCalmingActionsChange,
            onUnwantedActionsChange = viewModel::onUnwantedActionsChange,
            onUrgentContactSignalsChange = viewModel::onUrgentContactSignalsChange,
            onGroundingStepsChange = viewModel::onGroundingStepsChange,
            onSafetySentenceChange = viewModel::onSafetySentenceChange,
            onHidesEmergencyPhoneChange = viewModel::onHidesEmergencyPhoneChange,
            onShare = {
                // 对应 iOS ShareLink(item: exportText)：拉起系统分享面板。
                context.startActivity(
                    Intent.createChooser(viewModel.buildShareIntent(), "分享安全计划文本")
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

/**
 * 无状态内容区，便于预览。自上而下对应 iOS Form 的各 Section：
 * 顶部说明 → 紧急联系人 → 焦虑发作时 → 需要及时求助的情况 → 分享。
 */
@Composable
fun SafetyPlanContent(
    state: SafetyPlanViewModel.UiState,
    onEmergencyContactNameChange: (String) -> Unit,
    onEmergencyContactPhoneChange: (String) -> Unit,
    onDoctorOrHospitalNoteChange: (String) -> Unit,
    onNeededHelpDuringAnxietyChange: (String) -> Unit,
    onHelpfulCalmingActionsChange: (String) -> Unit,
    onUnwantedActionsChange: (String) -> Unit,
    onUrgentContactSignalsChange: (String) -> Unit,
    onGroundingStepsChange: (String) -> Unit,
    onSafetySentenceChange: (String) -> Unit,
    onHidesEmergencyPhoneChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = state.plan

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 顶部说明，对应 iOS 第一个 Section 的免责文案。
        SafetyBanner(
            text = "这是你自己填的应急信息卡，不是医疗建议。紧急情况请联系家人、医生或急救。",
            style = SafetyBannerStyle.NOTICE
        )

        // ---- 紧急联系人 ----
        SectionHeader("紧急联系人")
        OutlinedTextField(
            value = plan.emergencyContactName,
            onValueChange = onEmergencyContactNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("紧急联系人姓名") },
            singleLine = true
        )
        OutlinedTextField(
            value = plan.emergencyContactPhone,
            onValueChange = onEmergencyContactPhoneChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("紧急联系人电话") },
            // 对应 iOS keyboardType(.phonePad)。
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true
        )
        OutlinedTextField(
            value = plan.doctorOrHospitalNote,
            onValueChange = onDoctorOrHospitalNoteChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("医生/医院备注") },
            // 对应 iOS lineLimit(2...5)。
            minLines = 2,
            maxLines = 5
        )

        // ---- 焦虑发作时 ----
        SectionHeader("焦虑发作时")
        OutlinedTextField(
            value = plan.neededHelpDuringAnxiety,
            onValueChange = onNeededHelpDuringAnxietyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("我通常需要什么帮助") },
            minLines = 2,
            maxLines = 6
        )
        OutlinedTextField(
            value = plan.helpfulCalmingActions,
            onValueChange = onHelpfulCalmingActionsChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("对我有效的安抚方式") },
            minLines = 2,
            maxLines = 6
        )
        OutlinedTextField(
            value = plan.unwantedActions,
            onValueChange = onUnwantedActionsChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("我不希望别人怎么做") },
            minLines = 2,
            maxLines = 6
        )

        // ---- 需要及时求助的情况 ----
        SectionHeader("需要及时求助的情况")
        OutlinedTextField(
            value = plan.urgentContactSignals,
            onValueChange = onUrgentContactSignalsChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("出现哪些情况需要立刻联系家人/医生/急救") },
            minLines = 2,
            maxLines = 6
        )
        OutlinedTextField(
            value = plan.groundingSteps,
            onValueChange = onGroundingStepsChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("常用呼吸 / grounding 步骤") },
            minLines = 2,
            maxLines = 6
        )
        OutlinedTextField(
            value = plan.safetySentence,
            onValueChange = onSafetySentenceChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("自定义安全句子") },
            // 对应 iOS lineLimit(2...4)。
            minLines = 2,
            maxLines = 4
        )

        // ---- 分享 ----
        SectionHeader("分享")
        ShareSection(
            exportText = state.exportText,
            hidesEmergencyPhone = state.redactionOptions.hidesEmergencyPhone,
            onHidesEmergencyPhoneChange = onHidesEmergencyPhoneChange,
            onShare = onShare
        )
        // 分享区脚注，逐字对应 iOS Section footer。
        Text(
            text = "分享之前，确认对方是可信的人。安全计划里可能有你的联系人和就医信息。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp)
        )
    }
}

// Section 小标题，对应 iOS Form 的 Section 标题样式。
@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

/**
 * 分享区：隐藏电话开关 + 复制文本 + 分享文本。
 * 对应 iOS 最后一个 Section 的 Toggle / 复制 Button / ShareLink。
 */
@Composable
private fun ShareSection(
    exportText: String,
    hidesEmergencyPhone: Boolean,
    onHidesEmergencyPhoneChange: (Boolean) -> Unit,
    onShare: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // 「已复制」临时态，对应 iOS @State copied。
    var copied by remember { mutableStateOf(false) }

    // 隐藏电话开关，对应 iOS Toggle("分享时隐藏紧急联系人电话")。
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "分享时隐藏紧急联系人电话",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = hidesEmergencyPhone,
            onCheckedChange = onHidesEmergencyPhoneChange
        )
    }

    // 复制按钮，对应 iOS 复制 Button：写剪贴板并切换文案到「已复制安全计划」。
    OutlinedButton(
        onClick = {
            clipboard.setText(AnnotatedString(exportText))
            copied = true
            scope.launch { delay(2000); copied = false }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
            contentDescription = null
        )
        Text(
            text = if (copied) "已复制安全计划" else "复制安全计划文本",
            modifier = Modifier.padding(start = 8.dp)
        )
    }

    // 分享按钮，对应 iOS ShareLink「分享安全计划文本」。
    OutlinedButton(
        onClick = onShare,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Filled.Share, contentDescription = null)
        Text(
            text = "分享安全计划文本",
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/**
 * 离开页面时执行兜底保存，对应 iOS .onDisappear(perform: save)。
 * 借助 DisposableEffect 在 Composable 退出组合时触发 onSave。
 */
@Composable
private fun DisposableSave(onSave: () -> Unit) {
    val currentOnSave by rememberUpdatedState(onSave)
    DisposableEffect(Unit) {
        onDispose { currentOnSave() }
    }
}
