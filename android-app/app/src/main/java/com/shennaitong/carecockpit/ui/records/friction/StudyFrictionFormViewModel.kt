package com.shennaitong.carecockpit.ui.records.friction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.smartdefaults.SmartDefaultsService
import com.shennaitong.carecockpit.domain.validation.StudyFrictionValidator
import com.shennaitong.carecockpit.domain.validation.ValidationMessage
import com.shennaitong.carecockpit.domain.validation.hasErrors
import com.shennaitong.carecockpit.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/**
 * 学习卡顿记录表单 ViewModel，对应 iOS StudyFrictionFormViewModel。
 * 新增模式用默认值；编辑模式通过 SavedStateHandle 取 "id" 后一次性读取记录填充。
 */
@HiltViewModel
class StudyFrictionFormViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // 表单可编辑状态。所有默认值逐字对应 iOS init 里的 ?? 兜底值。
    data class FormUiState(
        val time: Instant = Instant.now(),
        val subject: String = SUBJECT_PLACEHOLDER,
        val plannedTask: String = "",
        val selectedFrictionTypes: Set<String> = emptySet(),
        val minimumNextStep: String = "只打开书",
        val completedMinimumStep: Boolean = false,
        val note: String = "",
        val validationMessages: List<ValidationMessage> = emptyList(),
        // 对应 iOS isNew：existingLog == nil。
        val isNew: Boolean = true,
        // 保存成功标记，供屏幕侧消费后关闭页面。
        val isSaved: Boolean = false,
        // 对应 iOS saveError：保存抛错时存放错误信息。
        val saveError: String? = null
    )

    private val _uiState = MutableStateFlow(FormUiState())
    val uiState: StateFlow<FormUiState> = _uiState.asStateFlow()

    // 编辑模式下持有原始记录，保存时保留其 id 与 createdAt。
    private var existingLog: StudyFrictionLog? = null

    init {
        // SavedStateHandle 取可选参数 "id"：为空走新增，有值走编辑。
        val id = savedStateHandle.get<String>(Routes.ARG_ID)
        if (id == null) {
            _uiState.update { it.copy(isNew = true) }
            applySmartDefaults()
        } else {
            _uiState.update { it.copy(isNew = false) }
            loadExisting(id)
        }
    }

    // A6：新增时把「最小下一步」预填为最近常用动作（纯逻辑在 SmartDefaultsService）。逐项对齐 iOS init。
    // 仅 minimumNextStep 走智能默认（与 iOS 一致，subject/卡顿类型不预填）；无历史回退「只打开书」。
    // init 只在表单初始化时跑一次（用户尚未输入），新增表单直接填默认；编辑模式不套用。
    private fun applySmartDefaults() {
        viewModelScope.launch {
            // 历史按时间降序传入（最近在前），与 iOS recentLogs 口径一致。
            val recent = repository.getFrictions().sortedByDescending { it.time }
            val step = SmartDefaultsService.minimumNextStepDefault(recent)
            _uiState.update { state ->
                if (!state.isNew) return@update state
                state.copy(minimumNextStep = step)
            }
        }
    }

    // 一次性读取目标记录并填充表单（对应 iOS init 用 existingLog 填充各字段）。
    private fun loadExisting(id: String) {
        viewModelScope.launch {
            val targetId = runCatching { UUID.fromString(id) }.getOrNull() ?: return@launch
            val log = repository.getFrictions().firstOrNull { it.id == targetId } ?: return@launch
            existingLog = log
            _uiState.update {
                it.copy(
                    time = log.time,
                    // iOS: existingLog?.subject ?? "未填写"，subject 为空时回落到占位。
                    subject = log.subject ?: SUBJECT_PLACEHOLDER,
                    plannedTask = log.plannedTask,
                    selectedFrictionTypes = log.frictionTypes.toSet(),
                    minimumNextStep = log.minimumNextStep,
                    completedMinimumStep = log.completedMinimumStep,
                    note = log.note,
                    isNew = false
                )
            }
        }
    }

    // ---- 字段更新方法 ----
    fun onTimeChange(value: Instant) = _uiState.update { it.copy(time = value) }
    fun onSubjectChange(value: String) = _uiState.update { it.copy(subject = value) }
    fun onPlannedTaskChange(value: String) = _uiState.update { it.copy(plannedTask = value) }
    fun onMinimumNextStepChange(value: String) = _uiState.update { it.copy(minimumNextStep = value) }
    fun onCompletedMinimumStepChange(value: Boolean) =
        _uiState.update { it.copy(completedMinimumStep = value) }

    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    // 卡顿类型多选切换，供 MultiSelectChipGroup 回调使用。
    fun onFrictionTypeToggle(option: String) {
        _uiState.update { state ->
            val updated = state.selectedFrictionTypes.toMutableSet().apply {
                if (!add(option)) remove(option)
            }
            state.copy(selectedFrictionTypes = updated)
        }
    }

    /**
     * 保存逻辑逐行对照 iOS save：
     * 先校验，hasErrors 则只写回消息不保存；
     * 否则规范化字段（trim、占位回落、Set->排序 List）后构造记录调 repository.upsert。
     */
    fun save() {
        val current = _uiState.value
        val messages = StudyFrictionValidator.validate(
            plannedTask = current.plannedTask,
            minimumNextStep = current.minimumNextStep
        )
        if (messages.hasErrors) {
            _uiState.update { it.copy(validationMessages = messages) }
            return
        }

        val now = Instant.now()
        val trimmedTask = current.plannedTask.trim()
        // iOS: subject == "未填写" ? nil : subject。
        val normalizedSubject = if (current.subject == SUBJECT_PLACEHOLDER) null else current.subject
        // iOS: trimmedTask.isEmpty ? "未填写" : trimmedTask。
        val normalizedTask = if (trimmedTask.isEmpty()) "未填写" else trimmedTask
        val trimmedNote = current.note.trim()
        val sortedFrictionTypes = current.selectedFrictionTypes.sorted()

        val existing = existingLog
        val log = if (existing != null) {
            // 编辑：保留 id 与 createdAt，更新各字段与 updatedAt。
            existing.copy(
                time = current.time,
                subject = normalizedSubject,
                plannedTask = normalizedTask,
                frictionTypes = sortedFrictionTypes,
                minimumNextStep = current.minimumNextStep,
                completedMinimumStep = current.completedMinimumStep,
                note = trimmedNote,
                updatedAt = now
            )
        } else {
            // 新增：createdAt 与 updatedAt 同为 now，对应 iOS 构造参数。
            StudyFrictionLog(
                time = current.time,
                subject = normalizedSubject,
                plannedTask = normalizedTask,
                frictionTypes = sortedFrictionTypes,
                minimumNextStep = current.minimumNextStep,
                completedMinimumStep = current.completedMinimumStep,
                note = trimmedNote,
                createdAt = now,
                updatedAt = now
            )
        }

        viewModelScope.launch {
            try {
                repository.upsert(log)
                existingLog = log
                _uiState.update {
                    it.copy(validationMessages = messages, saveError = null, isSaved = true)
                }
            } catch (e: Exception) {
                // 对应 iOS catch 分支：记录错误信息，不置 isSaved。
                _uiState.update { it.copy(validationMessages = messages, saveError = e.message) }
            }
        }
    }

    companion object {
        // “未填写”占位：subject 选择器用它表示未指定科目，保存时回落为 null。对应 iOS 同名常量。
        const val SUBJECT_PLACEHOLDER = "未填写"

        // 科目可选项，逐字对应 iOS subjectOptions。
        val SUBJECT_OPTIONS = listOf("未填写", "数学", "物理", "化学", "生物", "语文", "英语", "其他")

        // 卡顿类型可选项，逐字对应 iOS frictionOptions。
        val FRICTION_OPTIONS = listOf(
            "不知道学什么", "任务太大", "题太难", "害怕落后", "身体困",
            "情绪堵住", "桌面太乱", "药后乏力", "手机分心", "其他"
        )
    }
}
