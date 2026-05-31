package com.shennaitong.carecockpit.ui.records.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.voice.VoiceDraft
import com.shennaitong.carecockpit.domain.voice.VoiceIntentParser
import com.shennaitong.carecockpit.domain.voice.VoiceRecordType
import com.shennaitong.carecockpit.platform.voice.VoiceTranscriber
import com.shennaitong.carecockpit.platform.voice.VoiceTranscriptionError
import com.shennaitong.carecockpit.platform.voice.VoiceTranscriptionEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

// A3 语音速记的 UI 状态机（契约 WS-4.2）。
// 流程：按住说话(start) → 设备端转写(Partial/Completed) → 解析意图成草稿 → 预览 → 确认才落库。
// 守 R1（转写由注入的设备端 VoiceTranscriber 完成，不走云）、R12（能力缺失/被拒降级不崩，给引导文案）。
@HiltViewModel
class VoiceQuickNoteViewModel @Inject constructor(
    private val transcriber: VoiceTranscriber,
    private val repository: CareCockpitRepository
) : ViewModel() {

    // UI 阶段。
    enum class Phase {
        IDLE,        // 待命：显示「按住说话」
        LISTENING,   // 录音转写中
        PREVIEW,     // 出草稿，等用户确认/修改类型
        SAVED,       // 已落库
        DEGRADED     // 降级：能力缺失/被拒，引导手动输入
    }

    data class UiState(
        val phase: Phase = Phase.IDLE,
        // 转写实时回显文本（LISTENING 阶段的中间结果）。
        val liveTranscript: String = "",
        // 预览阶段的草稿（含目标类型与置信度）。
        val draft: VoiceDraft? = null,
        // 降级/错误时给用户的一句话引导（R12，不外传）。
        val message: String? = null,
        // 转写能力是否可用（探测结果，决定入口是否置灰）。
        val isAvailable: Boolean = true
    )

    private val _uiState = MutableStateFlow(UiState(isAvailable = transcriber.isAvailable()))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // 按下「按住说话」：开始设备端转写。需调用方已确保持有麦克风权限。
    fun startListening() {
        _uiState.update { it.copy(phase = Phase.LISTENING, liveTranscript = "", message = null, draft = null) }
        transcriber.start { event -> handleEvent(event) }
    }

    // 松手：结束转写，等待最终结果（onResults → Completed）。
    fun stopListening() {
        transcriber.stop()
    }

    // 权限被拒：直接进入降级态，引导手动输入（不崩）。
    fun onPermissionDenied() {
        transcriber.cancel()
        _uiState.update {
            it.copy(
                phase = Phase.DEGRADED,
                message = "没有麦克风权限，语音速记暂时用不了。你可以直接手动记一笔。"
            )
        }
    }

    // 转写事件处理：中间结果回显，最终结果解析成草稿，错误降级。
    private fun handleEvent(event: VoiceTranscriptionEvent) {
        when (event) {
            is VoiceTranscriptionEvent.Partial ->
                _uiState.update { it.copy(liveTranscript = event.text) }

            is VoiceTranscriptionEvent.Completed -> {
                val draft = VoiceIntentParser.draft(event.text, event.confidence)
                _uiState.update {
                    if (draft.isBlank) {
                        it.copy(phase = Phase.IDLE, message = "没听清，再试一次？", liveTranscript = "")
                    } else {
                        it.copy(phase = Phase.PREVIEW, draft = draft, liveTranscript = draft.transcript)
                    }
                }
            }

            is VoiceTranscriptionEvent.Error ->
                _uiState.update { it.copy(phase = Phase.DEGRADED, message = messageFor(event.reason)) }
        }
    }

    // 预览阶段用户手动改目标类型（如解析为 UNKNOWN 或判错时）。
    fun onChangeTargetType(type: VoiceRecordType) {
        _uiState.update { state ->
            state.draft?.let { state.copy(draft = it.copy(targetType = type)) } ?: state
        }
    }

    // 确认：把草稿落成对应类型的最小记录（note = 转写文本），用户后续可在记录列表里补细节。
    // 这是唯一的落库点——只有用户在预览页主动确认才写入（不静默落库，守契约）。
    fun confirm() {
        val draft = _uiState.value.draft ?: return
        if (draft.isBlank) return
        val confirmed = draft.confirmed()
        viewModelScope.launch {
            try {
                persist(confirmed)
                _uiState.update {
                    it.copy(phase = Phase.SAVED, draft = confirmed, message = "记好了，回看时可以补细节。")
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(message = "保存失败：${t.message ?: t}") }
            }
        }
    }

    // 取消草稿，回到待命。
    fun reset() {
        transcriber.cancel()
        _uiState.update { UiState(isAvailable = transcriber.isAvailable()) }
    }

    override fun onCleared() {
        transcriber.cancel()
        super.onCleared()
    }

    // 把已确认草稿映射成最小记录并落库。UNKNOWN 兜底落成「每日状态」备注，避免丢失用户口述。
    private suspend fun persist(draft: VoiceDraft) {
        val now = Instant.now()
        val note = draft.transcript
        when (draft.targetType) {
            VoiceRecordType.EPISODE ->
                repository.upsert(AnxietyEpisode(startTime = now, note = note, createdAt = now, updatedAt = now))
            VoiceRecordType.MEDICATION ->
                repository.upsert(MedicationLog(time = now, note = note, createdAt = now, updatedAt = now))
            VoiceRecordType.SLEEP ->
                repository.upsert(SleepSession(startTime = now, note = note, createdAt = now, updatedAt = now))
            VoiceRecordType.FRICTION ->
                repository.upsert(StudyFrictionLog(time = now, note = note, createdAt = now, updatedAt = now))
            VoiceRecordType.CHECK_IN, VoiceRecordType.UNKNOWN ->
                repository.upsert(DailyCheckIn(date = now, note = note, createdAt = now, updatedAt = now))
        }
    }

    // 错误原因 → 用户可读引导（R12，措辞中性、不诊断）。
    private fun messageFor(reason: VoiceTranscriptionError): String = when (reason) {
        VoiceTranscriptionError.unavailable ->
            "这台设备暂时不支持语音速记，你可以直接手动记一笔。"
        VoiceTranscriptionError.permissionDenied ->
            "没有麦克风权限，语音速记暂时用不了。你可以直接手动记一笔。"
        VoiceTranscriptionError.onDeviceUnsupported ->
            "设备端中文语音模型不可用（为保护隐私不走云端）。你可以直接手动记一笔。"
        VoiceTranscriptionError.noSpeech ->
            "没听到声音，再试一次？也可以直接手动记一笔。"
        VoiceTranscriptionError.failed ->
            "语音速记出了点问题，你可以直接手动记一笔。"
    }
}
