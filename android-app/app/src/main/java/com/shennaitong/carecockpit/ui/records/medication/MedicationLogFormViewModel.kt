package com.shennaitong.carecockpit.ui.records.medication

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.preferences.RecordTemplateStore
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RecordTemplate
import com.shennaitong.carecockpit.domain.model.RecordTemplateKind
import com.shennaitong.carecockpit.domain.smartdefaults.RecordTemplateService
import com.shennaitong.carecockpit.domain.smartdefaults.SmartDefaultsService
import com.shennaitong.carecockpit.domain.validation.MedicationLogValidator
import com.shennaitong.carecockpit.domain.validation.ValidationMessage
import com.shennaitong.carecockpit.domain.validation.hasErrors
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

// 表单 UI 状态：包含所有可编辑字段 + 校验消息 + 保存标记。
// 字段默认值逐行对应 iOS MedicationLogFormViewModel 的 init。
data class MedicationLogFormUiState(
    val time: Instant = Instant.now(),
    val medicineName: String = "",
    val doseText: String = "按医嘱",
    val reason: String = "医生安排",
    val effectOnsetMinutesText: String = "",
    val sedationLevel: Int = 0,
    val sedationDurationHoursText: String = "",
    val selectedSideEffects: Set<String> = emptySet(),
    val note: String = "",
    val validationMessages: List<ValidationMessage> = emptyList(),
    // 对应 iOS saveError：保存失败时承载错误信息（成功时为 null）。
    val saveError: String? = null,
    // 对应 iOS isNew：编辑模式为 false，新增模式为 true。
    val isNew: Boolean = true,
    // 保存成功后置 true，供 UI 触发返回/关闭。
    val isSaved: Boolean = false
)

@HiltViewModel
class MedicationLogFormViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val templateStore: RecordTemplateStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // 可选导航参数 "id"：存在即编辑模式，缺省即新增模式。
    private val recordId: UUID? = savedStateHandle.get<String>("id")?.let { raw ->
        runCatching { UUID.fromString(raw) }.getOrNull()
    }

    // 编辑模式下持有原始记录，保存时沿用其 id/createdAt 等不可编辑字段。
    private var existingLog: MedicationLog? = null

    private val _uiState = MutableStateFlow(MedicationLogFormUiState(isNew = recordId == null))
    val uiState: StateFlow<MedicationLogFormUiState> = _uiState.asStateFlow()

    // A8 该类型可用模板列表（供 UI 一键带出）。
    val templates: StateFlow<List<RecordTemplate>> =
        templateStore.observe(RecordTemplateKind.MEDICATION)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // 编辑模式：从 repository 一次性读取对应记录填充表单。
        if (recordId != null) {
            viewModelScope.launch {
                val log = repository.getMedications().firstOrNull { it.id == recordId }
                if (log != null) {
                    existingLog = log
                    _uiState.update {
                        it.copy(
                            time = log.time,
                            medicineName = log.medicineName,
                            doseText = log.doseText,
                            reason = log.reason,
                            // effectOnsetMinutes?.map(String.init) ?? "" 的等价转换。
                            effectOnsetMinutesText = log.effectOnsetMinutes?.toString() ?: "",
                            sedationLevel = log.sedationLevel,
                            // iOS 用 "%.1f" 格式化保留一位小数。
                            sedationDurationHoursText = log.sedationDurationHours
                                ?.let { hours -> String.format("%.1f", hours) } ?: "",
                            selectedSideEffects = log.sideEffects.toSet(),
                            note = log.note,
                            isNew = false
                        )
                    }
                }
            }
        } else {
            applySmartDefaults()
        }
    }

    // A6：新增时按「上次输入 + 时段」预填药名/剂量/原因。逐行对齐 iOS init 的智能默认值套用。
    // SmartDefaultsService.medicationDefaults 已含兜底（无历史时药名空、剂量「按医嘱」、原因按时段/「医生安排」）。
    // init 只在表单初始化时跑一次（此时用户尚未输入），直接以默认值填充新表单，编辑模式不套用。
    private fun applySmartDefaults() {
        viewModelScope.launch {
            // 历史按时间降序传入（最近在前），与 iOS recentLogs 口径一致。
            val recent = repository.getMedications().sortedByDescending { it.time }
            val defaults = SmartDefaultsService.medicationDefaults(recent, Instant.now())
            _uiState.update { state ->
                if (!state.isNew) return@update state
                state.copy(
                    medicineName = defaults.medicineName,
                    doseText = defaults.doseText,
                    reason = defaults.reason
                )
            }
        }
    }

    fun onTimeChange(value: Instant) = _uiState.update { it.copy(time = value) }

    fun onMedicineNameChange(value: String) = _uiState.update { it.copy(medicineName = value) }

    fun onDoseTextChange(value: String) = _uiState.update { it.copy(doseText = value) }

    fun onReasonChange(value: String) = _uiState.update { it.copy(reason = value) }

    fun onEffectOnsetMinutesTextChange(value: String) =
        _uiState.update { it.copy(effectOnsetMinutesText = value) }

    fun onSedationLevelChange(value: Int) = _uiState.update { it.copy(sedationLevel = value) }

    fun onSedationDurationHoursTextChange(value: String) =
        _uiState.update { it.copy(sedationDurationHoursText = value) }

    // 切换某个副作用选项（多选）。
    fun onSideEffectToggle(option: String) = _uiState.update {
        val updated = if (it.selectedSideEffects.contains(option)) {
            it.selectedSideEffects - option
        } else {
            it.selectedSideEffects + option
        }
        it.copy(selectedSideEffects = updated)
    }

    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    // 对应 iOS selectPharmacyItem：从药房菜单选中药品时回填药名与剂量。
    fun selectPharmacyItem(item: MedicationItem) = _uiState.update {
        val newDose = if (item.currentDose.isNotEmpty()) item.currentDose else it.doseText
        it.copy(medicineName = item.name, doseText = newDose)
    }

    // 保存：逐行对照 iOS save。校验失败则写回消息且不保存；通过则 upsert 后置 isSaved。
    fun save() {
        val current = _uiState.value

        val messages = MedicationLogValidator.validate(
            medicineName = current.medicineName,
            doseText = current.doseText,
            sedationLevel = current.sedationLevel,
            sedationDurationHoursText = current.sedationDurationHoursText
        )
        _uiState.update { it.copy(validationMessages = messages) }
        if (messages.hasErrors) return

        val now = Instant.now()
        val trimmedMedicineName = current.medicineName.trim()
        val trimmedDose = current.doseText.trim()
        // 空药名归一为 "未填写"，空剂量归一为 "按医嘱"。
        val normalizedName = trimmedMedicineName.ifEmpty { "未填写" }
        val normalizedDose = trimmedDose.ifEmpty { "按医嘱" }
        val effectOnset = current.effectOnsetMinutesText.trim().toIntOrNull()
        val sedationDuration = current.sedationDurationHoursText.trim().toDoubleOrNull()
        val trimmedNote = current.note.trim()
        // Set<String> 排序后转 List<String>，对应 iOS selectedSideEffects.sorted()。
        val sortedSideEffects = current.selectedSideEffects.sorted()

        val existing = existingLog
        // 编辑模式沿用原 id/createdAt；新增模式生成新记录。
        val log = if (existing != null) {
            existing.copy(
                time = current.time,
                medicineName = normalizedName,
                doseText = normalizedDose,
                reason = current.reason,
                effectOnsetMinutes = effectOnset,
                sedationLevel = current.sedationLevel,
                sedationDurationHours = sedationDuration,
                sideEffects = sortedSideEffects,
                note = trimmedNote,
                updatedAt = now
            )
        } else {
            MedicationLog(
                time = current.time,
                medicineName = normalizedName,
                doseText = normalizedDose,
                reason = current.reason,
                effectOnsetMinutes = effectOnset,
                sedationLevel = current.sedationLevel,
                sedationDurationHours = sedationDuration,
                sideEffects = sortedSideEffects,
                note = trimmedNote,
                createdAt = now,
                updatedAt = now
            )
        }

        viewModelScope.launch {
            try {
                repository.upsert(log)
                _uiState.update { it.copy(saveError = null, isSaved = true) }
            } catch (e: Exception) {
                // 对应 iOS catch：记录错误信息，不置 isSaved。
                _uiState.update { it.copy(saveError = e.message ?: e.toString()) }
            }
        }
    }

    // A8 套用模板：把模板负载里有值的字段一键带入表单（不落库，用户可改后再保存）。
    // 未提供（null）的字段保持原值，避免清空用户输入（对齐 iOS RecordTemplateService.apply）。
    fun applyTemplate(template: RecordTemplate) {
        if (template.kind != RecordTemplateKind.MEDICATION) return
        val p = template.payload
        _uiState.update { state ->
            state.copy(
                medicineName = p.medicineName ?: state.medicineName,
                doseText = p.doseText ?: state.doseText,
                reason = p.reason ?: state.reason,
                selectedSideEffects = p.sideEffects?.toSet() ?: state.selectedSideEffects,
                note = p.note ?: state.note
            )
        }
    }

    // A8 存为模板：把当前表单内容抽成负载存为高频模板。名字为空时回退 kind.displayName。
    fun saveAsTemplate(name: String) {
        val state = _uiState.value
        val draft = MedicationLog(
            medicineName = state.medicineName.trim(),
            doseText = state.doseText.trim().ifEmpty { "按医嘱" },
            reason = state.reason,
            sideEffects = state.selectedSideEffects.sorted(),
            note = state.note.trim()
        )
        val payload = RecordTemplateService.payload(from = draft)
        viewModelScope.launch {
            val sortOrder = templateStore.load().count { it.kind == RecordTemplateKind.MEDICATION }
            templateStore.upsert(
                RecordTemplateService.makeTemplate(name, RecordTemplateKind.MEDICATION, payload, sortOrder)
            )
        }
    }
}
