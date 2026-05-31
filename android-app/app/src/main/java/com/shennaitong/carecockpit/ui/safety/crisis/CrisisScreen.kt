package com.shennaitong.carecockpit.ui.safety.crisis

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.service.CrisisDialService

// 急救红：高对比、最显眼。危机界面「立即拨打急救」按钮固定用它（R7 置顶）。
private val EmergencyRed = Color(0xFFB3261E)

/**
 * 危机界面（服务 D1 一键求助 + D4 极简危机界面）。一屏直达：
 *   1. 顶部固定急救提示（R7 永远置顶）
 *   2. 立即拨打急救 120（大号红色按钮，永远第一个）
 *   3. 紧急联系人快拨（电话 / 短信，号码缺失引导去填，不崩）
 *   4. 离线急救信息卡（D6）
 *   5. 安全卡（D5，按触发场景分组展示）
 * 大字、高对比、最少选项。App 自身不充当干预者，只把人导向求助渠道。
 * 对应 iOS CrisisView。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrisisScreen(
    onBack: () -> Unit,
    onEditSafetyCards: () -> Unit,
    onEditEmergencyInfo: () -> Unit,
    onFillEmergencyContact: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CrisisViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("需要帮助") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        CrisisContent(
            state = state,
            onCallEmergency = { runDialAction(context, viewModel.emergencyServiceAction(), onFillEmergencyContact) },
            onCallContact = { runDialAction(context, viewModel.callContactAction(), onFillEmergencyContact) },
            onMessageContact = { runDialAction(context, viewModel.messageContactAction(), onFillEmergencyContact) },
            onEditSafetyCards = onEditSafetyCards,
            onEditEmergencyInfo = onEditEmergencyInfo,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

// 执行快拨动作：Open → 拉起拨号盘/短信草稿；MissingNumber → 引导去填，不崩（R12）。
private fun runDialAction(
    context: Context,
    action: CrisisDialService.Action,
    onMissingNumber: () -> Unit
) {
    when (action) {
        is CrisisDialService.Action.Open -> {
            // 短信用 ACTION_SENDTO（smsto:），拨号用 ACTION_DIAL（tel:）。DIAL 只打开拨号盘、不自动拨出，安全。
            val intent = if (action.uri.startsWith("smsto:")) {
                Intent(Intent.ACTION_SENDTO).apply { data = Uri.parse(action.uri) }
            } else {
                Intent(Intent.ACTION_DIAL).apply { data = Uri.parse(action.uri) }
            }
            try {
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                // 设备无拨号/短信能力时优雅降级，不崩（R12）。
                Toast.makeText(context, "这台设备好像不能直接拨号，请手动联系。", Toast.LENGTH_LONG).show()
            }
        }
        CrisisDialService.Action.MissingNumber -> onMissingNumber()
    }
}

// 无状态内容区，便于预览与测试。R7：急救提示 + 拨打急救按钮永远在最上方。
@Composable
fun CrisisContent(
    state: CrisisUiState,
    onCallEmergency: () -> Unit,
    onCallContact: () -> Unit,
    onMessageContact: () -> Unit,
    onEditSafetyCards: () -> Unit,
    onEditEmergencyInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ---- 顶部固定急救提示（R7 永远置顶）----
        Surface(
            color = EmergencyRed.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = AppConstants.CRISIS_TOP_NOTICE,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(16.dp)
            )
        }

        // ---- 立即拨打急救（大号红色按钮，永远第一个操作）----
        Button(
            onClick = onCallEmergency,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed)
        ) {
            Icon(
                imageVector = Icons.Filled.LocalHospital,
                contentDescription = null,
                modifier = Modifier.clearAndSetSemantics { }
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "立即拨打 ${AppConstants.EMERGENCY_SERVICE_LABEL}",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // ---- 紧急联系人快拨（D3）----
        SectionHeader("联系紧急联系人")
        if (state.hasEmergencyContactPhone) {
            val name = state.emergencyContactName?.takeIf { it.isNotBlank() } ?: "紧急联系人"
            Text(
                text = "$name · ${state.emergencyContactPhone}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigActionButton(
                    text = "打电话",
                    icon = Icons.Filled.Call,
                    onClick = onCallContact,
                    modifier = Modifier.weight(1f)
                )
                BigActionButton(
                    text = "发短信",
                    icon = Icons.Filled.Sms,
                    onClick = onMessageContact,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // 号码缺失：引导去填，不崩（R12）。
            Text(
                text = "你还没填紧急联系人电话。填好后，这里就能一键联系到 ta。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onCallContact,
                modifier = Modifier.fillMaxWidth()
            ) { Text("去填写紧急联系人") }
        }

        // ---- 离线急救信息卡（D6）----
        SectionHeader("我的急救信息")
        val info = state.emergencyInfoCard
        if (state.hasEmergencyInfo && info != null) {
            EmergencyInfoSummary(card = info)
            OutlinedButton(onClick = onEditEmergencyInfo, modifier = Modifier.fillMaxWidth()) {
                Text("编辑急救信息")
            }
        } else {
            Text(
                text = "可以提前填好病史、过敏、当前用药和紧急联系人。危机时不用联网也能给到帮你的人。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onEditEmergencyInfo, modifier = Modifier.fillMaxWidth()) {
                Text("填写急救信息")
            }
        }

        // ---- 安全卡（D5，按触发场景分组）----
        SectionHeader("我的安全计划")
        if (state.safetyCards.isEmpty()) {
            Text(
                text = "安全计划是你提前为自己写下的：发作时需要什么、怎么安抚、什么时候要立刻求助。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SafetyCardsByGroup(cards = state.safetyCards)
        }
        OutlinedButton(onClick = onEditSafetyCards, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.safetyCards.isEmpty()) "建立安全计划" else "编辑安全计划")
        }

        Spacer(modifier = Modifier.heightIn(min = 24.dp))
    }
}

// 大号操作按钮（高对比、易点），用于紧急联系人快拨。
@Composable
private fun BigActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 60.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.clearAndSetSemantics { })
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

// 离线急救信息摘要，只展示非空字段。
@Composable
private fun EmergencyInfoSummary(card: EmergencyInfoCard) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InfoRow("病史", card.medicalHistory)
            InfoRow("过敏", card.allergies)
            InfoRow("当前用药", card.currentMedications)
            InfoRow("紧急联系人", listOf(card.emergencyContactName, card.emergencyContactPhone)
                .filter { it.isNotBlank() }
                .joinToString(" · "))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

// 安全卡按触发场景分组展示（无标签的归到「随时」组）。
@Composable
private fun SafetyCardsByGroup(cards: List<SafetyCard>) {
    // 保持稳定顺序：按卡片首次出现的标签分组。无标签归「随时」。
    val grouped = linkedMapOf<String, MutableList<SafetyCard>>()
    cards.forEach { card ->
        val key = card.triggerTags.firstOrNull()?.takeIf { it.isNotBlank() } ?: "随时"
        grouped.getOrPut(key) { mutableListOf() }.add(card)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        grouped.forEach { (group, groupCards) ->
            Text(
                text = group,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            groupCards.forEach { card -> CrisisSafetyCard(card) }
        }
    }
}

@Composable
private fun CrisisSafetyCard(card: SafetyCard) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (card.title.isNotBlank()) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (card.content.isNotBlank()) {
                Text(text = card.content, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
}
