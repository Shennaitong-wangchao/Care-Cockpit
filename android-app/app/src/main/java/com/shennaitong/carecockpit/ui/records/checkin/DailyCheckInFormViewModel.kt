package com.shennaitong.carecockpit.ui.records.checkin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.smartdefaults.SmartDefaultsService
import com.shennaitong.carecockpit.domain.validation.DailyCheckInValidator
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

// 每日打卡表单 UI 状态：包含所有可编辑字段，对应 iOS DailyCheckInFormViewModel 的可变属性。
data class DailyCheckInFormUiState(
    val date: Instant = Instant.now(),
    val moodScore: Int = 5,
    val anxietyScore: Int = 5,
    val energyScore: Int = 5,
    val sleepHours: Double = 7.0,
    val sleepQuality: Int = 5,
    val bodyStatus: String = "未填写",
    val startupDifficulty: Int = 5,
    val note: String = "",
    // 上一次保存校验后落地的消息（error + warning），对应 iOS validationMessages。
    val validationMessages: List<ValidationMessage> = emptyList(),
    // 是否为新增模式，对应 iOS isNew。
    val isNew: Boolean = true,
    // 保存成功标记，供 UI 关闭页面。
    val isSaved: Boolean = false,
    // 保存失败信息，对应 iOS saveError。
    val saveError: String? = null
) {
    // 展示用校验消息：持久化消息 + 实时 warning（去重），对应 iOS displayedValidationMessages。
    val displayedValidationMessages: List<ValidationMessage>
        get() {
            val liveWarnings = DailyCheckInValidator.validate(
                moodScore = moodScore,
                anxietyScore = anxietyScore,
                energyScore = energyScore,
                sleepHours = sleepHours,
                sleepQuality = sleepQuality,
                startupDifficulty = startupDifficulty,
                note = note
            ).filter { it.severity == ValidationSeverity.WARNING }
            return validationMessages + liveWarnings.filter { warning ->
                validationMessages.none { it.text == warning.text }
            }
        }
}

@HiltViewModel
class DailyCheckInFormViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(DailyCheckInFormUiState())
    val uiState: StateFlow<DailyCheckInFormUiState> = _uiState.asStateFlow()

    // 编辑模式下持有原始记录，保留 id / createdAt，对应 iOS existingCheckIn。
    private var existingCheckIn: DailyCheckIn? = null

    init {
        val idArg: String? = savedStateHandle["id"]
        val targetId = idArg?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        if (targetId != null) {
            // 编辑模式：一次性读取对应记录填充。
            viewModelScope.launch {
                val record = repository.getCheckIns().firstOrNull { it.id == targetId }
                if (record != null) {
                    existingCheckIn = record
                    _uiState.update {
                        it.copy(
                            date = record.date,
                            moodScore = record.moodScore,
                            anxietyScore = record.anxietyScore,
                            energyScore = record.energyScore,
                            sleepHours = record.sleepHours,
                            sleepQuality = record.sleepQuality,
                            bodyStatus = record.bodyStatus ?: "未填写",
                            startupDifficulty = record.startupDifficulty,
                            note = record.note,
                            isNew = false
                        )
                    }
                }
            }
        }
        // 新增模式直接使用 UiState 默认值（与 iOS init 默认值一致）。
        if (targetId == null) {
            applySmartDefaults()
        }
    }

    // A6：新增时按最近历史均值预填各分数（纯逻辑在 SmartDefaultsService）。逐项对齐 iOS init。
    // 分数仅作输入起点，不驱动行为建议（R8）。无历史时回退中性默认（5 / 7 小时）。
    // init 只在表单初始化时跑一次（此时用户尚未输入），新增表单直接以均值填充；编辑模式不套用。
    // bodyStatus 不在均值范围内（保持「未填写」），与 iOS 一致。
    private fun applySmartDefaults() {
        viewModelScope.launch {
            // 历史按日期降序传入（最近在前），与 iOS recentCheckIns 口径一致。
            val recent = repository.getCheckIns().sortedByDescending { it.date }
            val defaults = SmartDefaultsService.checkInDefaults(recent)
            _uiState.update { state ->
                if (!state.isNew) return@update state
                state.copy(
                    moodScore = defaults.moodScore,
                    anxietyScore = defaults.anxietyScore,
                    energyScore = defaults.energyScore,
                    sleepHours = defaults.sleepHours,
                    sleepQuality = defaults.sleepQuality,
                    startupDifficulty = defaults.startupDifficulty
                )
            }
        }
    }

    fun onDateChange(value: Instant) = _uiState.update { it.copy(date = value) }

    fun onMoodScoreChange(value: Int) = _uiState.update { it.copy(moodScore = value) }

    fun onAnxietyScoreChange(value: Int) = _uiState.update { it.copy(anxietyScore = value) }

    fun onEnergyScoreChange(value: Int) = _uiState.update { it.copy(energyScore = value) }

    fun onSleepHoursChange(value: Double) = _uiState.update { it.copy(sleepHours = value) }

    fun onSleepQualityChange(value: Int) = _uiState.update { it.copy(sleepQuality = value) }

    fun onBodyStatusChange(value: String) = _uiState.update { it.copy(bodyStatus = value) }

    fun onStartupDifficultyChange(value: Int) = _uiState.update { it.copy(startupDifficulty = value) }

    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    // 调用 DailyCheckInValidator 校验当前字段，对应 iOS validate()。
    private fun validate(state: DailyCheckInFormUiState): List<ValidationMessage> =
        DailyCheckInValidator.validate(
            moodScore = state.moodScore,
            anxietyScore = state.anxietyScore,
            energyScore = state.energyScore,
            sleepHours = state.sleepHours,
            sleepQuality = state.sleepQuality,
            startupDifficulty = state.startupDifficulty,
            note = state.note
        )

    // 保存：逐行对照 iOS save()。
    fun save() {
        val state = _uiState.value
        val messages = validate(state)
        // 校验消息落地到 state（无论是否有错误，对应 iOS validationMessages = messages）。
        _uiState.update { it.copy(validationMessages = messages) }
        if (messages.hasErrors) return

        val now = Instant.now()
        val trimmedNote = state.note.trim()
        // bodyStatus 为“未填写”时归一化为 null，对应 iOS normalizedBodyStatus。
        val normalizedBodyStatus = if (state.bodyStatus == "未填写") null else state.bodyStatus

        val existing = existingCheckIn
        val checkIn = if (existing != null) {
            // 编辑模式：保留 id / createdAt，更新其余字段与 updatedAt。
            existing.copy(
                date = state.date,
                moodScore = state.moodScore,
                anxietyScore = state.anxietyScore,
                energyScore = state.energyScore,
                sleepHours = state.sleepHours,
                sleepQuality = state.sleepQuality,
                bodyStatus = normalizedBodyStatus,
                startupDifficulty = state.startupDifficulty,
                note = trimmedNote,
                updatedAt = now
            )
        } else {
            // 新增模式：createdAt 与 updatedAt 均为当前时间。
            DailyCheckIn(
                date = state.date,
                moodScore = state.moodScore,
                anxietyScore = state.anxietyScore,
                energyScore = state.energyScore,
                sleepHours = state.sleepHours,
                sleepQuality = state.sleepQuality,
                bodyStatus = normalizedBodyStatus,
                startupDifficulty = state.startupDifficulty,
                note = trimmedNote,
                createdAt = now,
                updatedAt = now
            )
        }

        viewModelScope.launch {
            runCatching { repository.upsert(checkIn) }
                .onSuccess {
                    _uiState.update { it.copy(saveError = null, isSaved = true) }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(saveError = error.localizedMessage ?: error.toString()) }
                }
        }
    }
}
