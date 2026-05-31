package com.shennaitong.carecockpit.ui.records.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.domain.voice.VoiceRecordType

// A3 语音速记界面（契约 WS-4.2）。
// 按住麦克风说话 → 设备端转写实时回显 → 松手出草稿预览 → 用户确认才落库。
// 守 R1（转写 on-device，由 ViewModel 注入的 transcriber 完成）、R12（无权限/不支持降级到手动，不崩）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceQuickNoteScreen(
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    viewModel: VoiceQuickNoteViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // RECORD_AUDIO 运行时权限：授权后立刻开始录音；拒绝则进入降级态引导手动输入。
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startListening() else viewModel.onPermissionDenied()
    }

    // 按下麦克风：已授权直接录，未授权先申请（守 R12，全程不崩）。
    val onPressStart: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) viewModel.startListening()
        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("语音速记") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        VoiceQuickNoteContent(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onPressStart = onPressStart,
            onRelease = viewModel::stopListening,
            onChangeType = viewModel::onChangeTargetType,
            onConfirm = viewModel::confirm,
            onReset = viewModel::reset,
            onManualEntry = onManualEntry
        )
    }
}

// 各目标类型的中文展示名（预览页用户改类型用）。与记录模块文案口径一致。
private val typeLabels: List<Pair<VoiceRecordType, String>> = listOf(
    VoiceRecordType.EPISODE to "发作",
    VoiceRecordType.MEDICATION to "用药",
    VoiceRecordType.CHECK_IN to "每日状态",
    VoiceRecordType.SLEEP to "睡眠",
    VoiceRecordType.FRICTION to "启动困难"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VoiceQuickNoteContent(
    state: VoiceQuickNoteViewModel.UiState,
    modifier: Modifier = Modifier,
    onPressStart: () -> Unit,
    onRelease: () -> Unit,
    onChangeType: (VoiceRecordType) -> Unit,
    onConfirm: () -> Unit,
    onReset: () -> Unit,
    onManualEntry: () -> Unit
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        when (state.phase) {
            // 待命 / 录音中：显示按住说话的麦克风。能力不可用时置灰并引导手动。
            VoiceQuickNoteViewModel.Phase.IDLE,
            VoiceQuickNoteViewModel.Phase.LISTENING -> {
                val listening = state.phase == VoiceQuickNoteViewModel.Phase.LISTENING

                if (!state.isAvailable) {
                    DegradedBlock(
                        message = "这台设备暂时不支持语音速记，你可以直接手动记一笔。",
                        onManualEntry = onManualEntry
                    )
                } else {
                    Text(
                        text = if (listening) "正在听…松手结束" else "按住下面的按钮说话",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    // 转写实时回显（中间结果）。
                    if (state.liveTranscript.isNotBlank()) {
                        Text(
                            text = state.liveTranscript,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center
                        )
                    }
                    // 按住说话的麦克风按钮：手指按下开始、抬起/取消结束（pointerInput 检测按压）。
                    Surface(
                        shape = CircleShape,
                        color = if (listening) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(96.dp)
                            .semantics { }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onPressStart()
                                        // 等待手指抬起或手势取消，二者都结束录音。
                                        tryAwaitRelease()
                                        onRelease()
                                    }
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "按住说话",
                                tint = if (listening) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Text(
                        text = "转写在本机完成，不上传、不联网。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    state.message?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
            }

            // 草稿预览：展示转写文本 + 目标类型选择 + 确认/重来。
            VoiceQuickNoteViewModel.Phase.PREVIEW -> {
                val draft = state.draft
                Text("听到的内容", style = MaterialTheme.typography.titleMedium)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = draft?.transcript.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                Text("记成哪一类？", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    typeLabels.forEach { (type, label) ->
                        FilterChip(
                            selected = draft?.targetType == type,
                            onClick = { onChangeType(type) },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = "确认后只记下这句话，细节可以回看时再补。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth()) { Text("确认记录") }
                OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("重来") }
            }

            // 已落库。
            VoiceQuickNoteViewModel.Phase.SAVED -> {
                Text(state.message ?: "记好了。", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Button(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("再记一笔") }
            }

            // 降级：能力缺失/被拒，引导手动输入（R12）。
            VoiceQuickNoteViewModel.Phase.DEGRADED -> {
                DegradedBlock(
                    message = state.message ?: "语音速记暂时用不了，你可以直接手动记一笔。",
                    onManualEntry = onManualEntry
                )
            }
        }
    }
}

// 降级提示块：一句话引导 + 跳手动输入入口（不空屏，守 R12）。
@Composable
private fun DegradedBlock(message: String, onManualEntry: () -> Unit) {
    Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Button(onClick = onManualEntry, modifier = Modifier.fillMaxWidth()) { Text("手动记一笔") }
}
