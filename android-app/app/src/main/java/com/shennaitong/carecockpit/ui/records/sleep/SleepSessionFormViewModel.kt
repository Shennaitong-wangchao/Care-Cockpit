package com.shennaitong.carecockpit.ui.records.sleep

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.smartdefaults.SmartDefaultsService
import com.shennaitong.carecockpit.domain.validation.SleepSessionValidator
import com.shennaitong.carecockpit.domain.validation.ValidationMessage
import com.shennaitong.carecockpit.domain.validation.ValidationSeverity
import com.shennaitong.carecockpit.domain.validation.hasErrors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository

// 睡眠记录表单状态。对应 iOS SleepSessionFormViewModel 的可编辑字段。
data class SleepSessionFormUiState(
    val startTime: Instant = Instant.now(),
    val endTime: Instant = Instant.now(),
    val hasEndTime: Boolean = false,
    val sleepType: String = "夜间睡眠",
    val sleepQuality: Int = 5,
    val wakeEnergy: Int = 5,
    val wakeMood: Int = 5,
    val preSleepState: Set<String> = emptySet(),
    val afterWakeState: Set<String> = emptySet(),
    val relatedMedication: Boolean = false,
    val relatedAnxiety: Boolean = false,
    val relatedIllness: Boolean = false,
    val note: String = "",
    // save() 校验后写入的消息（含 error）。对应 iOS validationMessages。
    val validationMessages: List<ValidationMessage> = emptyList(),
    val isNew: Boolean = true,
    val isSaved: Boolean = false,
    val saveError: String? = null
) {
    // 对应 iOS displayedValidationMessages：save 消息 + 实时 warning（按文案去重）。
    val displayedValidationMessages: List<ValidationMessage>
        get() {
            val duration = if (hasEndTime) {
                maxOf(0, ((endTime.toEpochMilli() - startTime.toEpochMilli()) / 60_000).toInt())
            } else {
                null
            }
            val liveWarnings = SleepSessionValidator.validate(
                startTime = startTime,
                endTime = if (hasEndTime) endTime else null,
                durationMinutes = duration,
                sleepQuality = sleepQuality,
                wakeEnergy = wakeEnergy,
                wakeMood = wakeMood,
                note = note
            ).filter { it.severity == ValidationSeverity.WARNING }
            return validationMessages + liveWarnings.filter { warning ->
                validationMessages.none { it.text == warning.text }
            }
        }
}

@HiltViewModel
class SleepSessionFormViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // 导航参数：id 为空表示新增，有值表示编辑（对应 iOS existingSession）。
    private val sessionId: String? = savedStateHandle.get<String>("id")

    // 预设睡眠类型（对应 iOS presetType），仅新增时生效。
    private val presetType: String? = savedStateHandle.get<String>("presetType")

    // 编辑时缓存已有记录，save 时复用 id/createdAt/isSampleData 等不可编辑字段。
    private var existingSession: SleepSession? = null

    // A6：睡眠类型默认值优先级（对齐 iOS）：编辑用既有 > 显式 presetType > 按当前时段智能推断（白天默认午睡）。
    // 这是纯函数（无 IO），直接在初始状态里算好，新增表单即带出合理起点。
    private val initialSleepType: String =
        presetType ?: SmartDefaultsService.sleepTypeDefault(Instant.now())

    private val _uiState = MutableStateFlow(
        SleepSessionFormUiState(
            sleepType = initialSleepType,
            isNew = sessionId == null
        )
    )
    val uiState: StateFlow<SleepSessionFormUiState> = _uiState.asStateFlow()

    init {
        if (sessionId != null) {
            loadExisting(sessionId)
        }
    }

    // 编辑模式：一次性从 repository 读取对应记录填充表单。
    private fun loadExisting(id: String) {
        viewModelScope.launch {
            val uuid = runCatching { UUID.fromString(id) }.getOrNull() ?: return@launch
            val session = repository.getSleepSessions().firstOrNull { it.id == uuid } ?: return@launch
            existingSession = session
            val now = Instant.now()
            _uiState.update {
                it.copy(
                    startTime = session.startTime,
                    endTime = session.endTime ?: now,
                    hasEndTime = session.endTime != null,
                    sleepType = session.sleepType,
                    sleepQuality = session.sleepQuality,
                    wakeEnergy = session.wakeEnergy,
                    wakeMood = session.wakeMood,
                    preSleepState = session.preSleepState.toSet(),
                    afterWakeState = session.afterWakeState.toSet(),
                    relatedMedication = session.relatedMedication,
                    relatedAnxiety = session.relatedAnxiety,
                    relatedIllness = session.relatedIllness,
                    note = session.note,
                    isNew = false
                )
            }
        }
    }

    fun onStartTimeChange(value: Instant) = _uiState.update { it.copy(startTime = value) }
    fun onEndTimeChange(value: Instant) = _uiState.update { it.copy(endTime = value) }
    fun onHasEndTimeChange(value: Boolean) = _uiState.update { it.copy(hasEndTime = value) }
    fun onSleepTypeChange(value: String) = _uiState.update { it.copy(sleepType = value) }
    fun onSleepQualityChange(value: Int) = _uiState.update { it.copy(sleepQuality = value) }
    fun onWakeEnergyChange(value: Int) = _uiState.update { it.copy(wakeEnergy = value) }
    fun onWakeMoodChange(value: Int) = _uiState.update { it.copy(wakeMood = value) }
    fun onRelatedMedicationChange(value: Boolean) = _uiState.update { it.copy(relatedMedication = value) }
    fun onRelatedAnxietyChange(value: Boolean) = _uiState.update { it.copy(relatedAnxiety = value) }
    fun onRelatedIllnessChange(value: Boolean) = _uiState.update { it.copy(relatedIllness = value) }
    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    // 切换睡前状态多选项（对应 iOS Set 的 insert/remove）。
    fun onTogglePreSleepState(option: String) = _uiState.update {
        it.copy(preSleepState = it.preSleepState.toggle(option))
    }

    // 切换醒后状态多选项。
    fun onToggleAfterWakeState(option: String) = _uiState.update {
        it.copy(afterWakeState = it.afterWakeState.toggle(option))
    }

    private fun Set<String>.toggle(option: String): Set<String> =
        if (contains(option)) this - option else this + option

    // 保存。逐行对照 iOS save：先解析 endTime/duration，校验，hasErrors 则只回写消息不保存。
    fun save() {
        val state = _uiState.value
        val resolvedEndTime = if (state.hasEndTime) state.endTime else null
        val duration = resolvedEndTime?.let {
            maxOf(0, ((it.toEpochMilli() - state.startTime.toEpochMilli()) / 60_000).toInt())
        }
        val messages = SleepSessionValidator.validate(
            startTime = state.startTime,
            endTime = resolvedEndTime,
            durationMinutes = duration,
            sleepQuality = state.sleepQuality,
            wakeEnergy = state.wakeEnergy,
            wakeMood = state.wakeMood,
            note = state.note
        )
        if (messages.hasErrors) {
            _uiState.update { it.copy(validationMessages = messages, isSaved = false) }
            return
        }

        val now = Instant.now()
        // 对应 iOS note.trimmingCharacters(in: .whitespacesAndNewlines)。
        val trimmedNote = state.note.trim()

        val existing = existingSession
        // 对应 iOS：编辑时 durationMinutes 置 nil，仅靠 endTime 计算；Set 排序后转 List。
        val session = if (existing != null) {
            existing.copy(
                startTime = state.startTime,
                endTime = resolvedEndTime,
                durationMinutes = null,
                sleepType = state.sleepType,
                sleepQuality = state.sleepQuality,
                wakeEnergy = state.wakeEnergy,
                wakeMood = state.wakeMood,
                preSleepState = state.preSleepState.sorted(),
                afterWakeState = state.afterWakeState.sorted(),
                relatedMedication = state.relatedMedication,
                relatedAnxiety = state.relatedAnxiety,
                relatedIllness = state.relatedIllness,
                note = trimmedNote,
                updatedAt = now
            )
        } else {
            SleepSession(
                startTime = state.startTime,
                endTime = resolvedEndTime,
                durationMinutes = null,
                sleepType = state.sleepType,
                sleepQuality = state.sleepQuality,
                wakeEnergy = state.wakeEnergy,
                wakeMood = state.wakeMood,
                preSleepState = state.preSleepState.sorted(),
                afterWakeState = state.afterWakeState.sorted(),
                relatedMedication = state.relatedMedication,
                relatedAnxiety = state.relatedAnxiety,
                relatedIllness = state.relatedIllness,
                note = trimmedNote,
                createdAt = now,
                updatedAt = now
            )
        }

        viewModelScope.launch {
            try {
                repository.upsert(session)
                existingSession = session
                _uiState.update {
                    it.copy(validationMessages = messages, saveError = null, isSaved = true)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(validationMessages = messages, saveError = e.message, isSaved = false)
                }
            }
        }
    }
}
