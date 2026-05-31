package com.shennaitong.carecockpit.ui.records.episode

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.preferences.RecordTemplateStore
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.RecordTemplate
import com.shennaitong.carecockpit.domain.model.RecordTemplateKind
import com.shennaitong.carecockpit.domain.smartdefaults.RecordTemplateService
import com.shennaitong.carecockpit.domain.validation.AnxietyEpisodeValidator
import com.shennaitong.carecockpit.domain.validation.ValidationMessage
import com.shennaitong.carecockpit.domain.validation.ValidationSeverity
import com.shennaitong.carecockpit.domain.validation.hasErrors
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

// 对应 iOS AnxietyEpisodeFormViewModel：焦虑发作记录的新增/编辑表单。
@HiltViewModel
class AnxietyEpisodeFormViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val templateStore: RecordTemplateStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // 表单 UI 状态：包含全部可编辑字段 + 校验消息 + 保存标志。
    data class FormUiState(
        val startTime: Instant = Instant.now(),
        val hasEndTime: Boolean = false,
        val endTime: Instant = Instant.now(),
        val intensity: Int = 5,
        val selectedSymptoms: Set<String> = emptySet(),
        val selectedTriggers: Set<String> = emptySet(),
        val selectedCopingActions: Set<String> = emptySet(),
        val medicationTaken: Boolean = false,
        val note: String = "",
        // B6 自由文本标签（用户随手敲，不预设语义）。
        val tags: List<String> = emptyList(),
        val validationMessages: List<ValidationMessage> = emptyList(),
        val isNew: Boolean = true,
        val isSaved: Boolean = false,
        val saveError: String? = null
    ) {
        // 对应 iOS validate()：基于当前字段实时跑校验器。
        val liveValidationMessages: List<ValidationMessage>
            get() = AnxietyEpisodeValidator.validate(
                startTime = startTime,
                endTime = if (hasEndTime) endTime else null,
                intensity = intensity,
                symptoms = selectedSymptoms,
                triggers = selectedTriggers,
                copingActions = selectedCopingActions
            )

        // 对应 iOS displayedValidationMessages：已存校验消息 + 实时 warning（按文案去重）。
        val displayedValidationMessages: List<ValidationMessage>
            get() {
                val liveWarnings = liveValidationMessages.filter { it.severity == ValidationSeverity.WARNING }
                return validationMessages + liveWarnings.filter { warning ->
                    validationMessages.none { it.text == warning.text }
                }
            }
    }

    // 编辑模式下从导航参数取记录 id；新增模式为 null。
    private val episodeId: UUID? = savedStateHandle.get<String>("id")
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { UUID.fromString(it) }.getOrNull() }

    // 编辑模式下保留原记录，保存时复用其 id 与 createdAt（对应 iOS existingEpisode）。
    private var existingEpisode: AnxietyEpisode? = null

    private val _uiState = MutableStateFlow(FormUiState(isNew = episodeId == null))
    val uiState: StateFlow<FormUiState> = _uiState.asStateFlow()

    // A8 该类型可用模板列表（供 UI 一键带出）。编辑模式也可展示，但套用通常用于新增。
    val templates: StateFlow<List<RecordTemplate>> =
        templateStore.observe(RecordTemplateKind.ANXIETY_EPISODE)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // 编辑模式：一次性读取记录填充表单；新增模式沿用默认值（对齐 iOS：发作表单不做 A6 预填）。
        if (episodeId != null) {
            viewModelScope.launch {
                val episode = repository.getEpisodes().firstOrNull { it.id == episodeId }
                if (episode != null) {
                    existingEpisode = episode
                    _uiState.update {
                        it.copy(
                            startTime = episode.startTime,
                            hasEndTime = episode.endTime != null,
                            endTime = episode.endTime ?: Instant.now(),
                            intensity = episode.intensity,
                            selectedSymptoms = episode.symptoms.toSet(),
                            selectedTriggers = episode.triggers.toSet(),
                            selectedCopingActions = episode.copingActions.toSet(),
                            medicationTaken = episode.medicationTaken,
                            note = episode.note,
                            tags = episode.tags,
                            isNew = false
                        )
                    }
                }
            }
        }
    }

    fun onStartTimeChange(value: Instant) = _uiState.update { it.copy(startTime = value) }

    fun onHasEndTimeChange(value: Boolean) = _uiState.update { it.copy(hasEndTime = value) }

    fun onEndTimeChange(value: Instant) = _uiState.update { it.copy(endTime = value) }

    fun onIntensityChange(value: Int) = _uiState.update { it.copy(intensity = value) }

    // 多选项的勾选切换，对应 MultiSelectChipGroup 的 onToggle。
    fun onToggleSymptom(option: String) = _uiState.update {
        it.copy(selectedSymptoms = it.selectedSymptoms.toggled(option))
    }

    fun onToggleTrigger(option: String) = _uiState.update {
        it.copy(selectedTriggers = it.selectedTriggers.toggled(option))
    }

    fun onToggleCopingAction(option: String) = _uiState.update {
        it.copy(selectedCopingActions = it.selectedCopingActions.toggled(option))
    }

    fun onMedicationTakenChange(value: Boolean) = _uiState.update { it.copy(medicationTaken = value) }

    fun onNoteChange(value: String) = _uiState.update { it.copy(note = value) }

    // B6 标签新增：去空白后去重（已存在则忽略）。
    fun onAddTag(tag: String) = _uiState.update {
        val t = tag.trim()
        if (t.isEmpty() || it.tags.contains(t)) it else it.copy(tags = it.tags + t)
    }

    fun onRemoveTag(tag: String) = _uiState.update { it.copy(tags = it.tags - tag) }

    private fun Set<String>.toggled(option: String): Set<String> =
        if (contains(option)) this - option else this + option

    // 对应 iOS save(into:)：先校验，hasErrors 则只写消息不保存；否则 upsert 并置 isSaved。
    fun save() {
        val state = _uiState.value
        val messages = AnxietyEpisodeValidator.validate(
            startTime = state.startTime,
            endTime = if (state.hasEndTime) state.endTime else null,
            intensity = state.intensity,
            symptoms = state.selectedSymptoms,
            triggers = state.selectedTriggers,
            copingActions = state.selectedCopingActions
        )
        // 与 iOS 一致：无论 warning/error 都先把消息写入 state。
        _uiState.update { it.copy(validationMessages = messages) }
        if (messages.hasErrors) return

        val now = Instant.now()
        val trimmedNote = state.note.trim()

        // 多选集合在保存时排序后转 List（对应 iOS Set.sorted()）。
        val episode = existingEpisode?.copy(
            startTime = state.startTime,
            endTime = if (state.hasEndTime) state.endTime else null,
            intensity = state.intensity,
            symptoms = state.selectedSymptoms.sorted(),
            triggers = state.selectedTriggers.sorted(),
            copingActions = state.selectedCopingActions.sorted(),
            medicationTaken = state.medicationTaken,
            note = trimmedNote,
            tags = state.tags,
            updatedAt = now
        ) ?: AnxietyEpisode(
            startTime = state.startTime,
            endTime = if (state.hasEndTime) state.endTime else null,
            intensity = state.intensity,
            symptoms = state.selectedSymptoms.sorted(),
            triggers = state.selectedTriggers.sorted(),
            copingActions = state.selectedCopingActions.sorted(),
            medicationTaken = state.medicationTaken,
            note = trimmedNote,
            tags = state.tags,
            createdAt = now,
            updatedAt = now
        )

        viewModelScope.launch {
            try {
                repository.upsert(episode)
                _uiState.update { it.copy(saveError = null, isSaved = true) }
            } catch (t: Throwable) {
                // 对应 iOS saveError：保存失败时记录错误，不置 isSaved。
                _uiState.update { it.copy(saveError = t.message ?: t.toString()) }
            }
        }
    }

    // A8 套用模板：把模板负载里有值的字段一键带入当前表单（不落库，用户仍可改后再保存）。
    // 未提供（null）的字段保持表单原值，避免清空用户已填内容（对齐 iOS RecordTemplateService.apply）。
    fun applyTemplate(template: RecordTemplate) {
        if (template.kind != RecordTemplateKind.ANXIETY_EPISODE) return
        val p = template.payload
        _uiState.update { state ->
            state.copy(
                intensity = p.intensity ?: state.intensity,
                selectedSymptoms = p.symptoms?.toSet() ?: state.selectedSymptoms,
                selectedTriggers = p.triggers?.toSet() ?: state.selectedTriggers,
                selectedCopingActions = p.copingActions?.toSet() ?: state.selectedCopingActions,
                note = p.note ?: state.note,
                tags = p.tags ?: state.tags
            )
        }
    }

    // A8 存为模板：把当前表单内容抽成负载存为高频模板，下次一键带出。名字为空时回退 kind.displayName。
    fun saveAsTemplate(name: String) {
        val state = _uiState.value
        val draft = AnxietyEpisode(
            intensity = state.intensity,
            symptoms = state.selectedSymptoms.sorted(),
            triggers = state.selectedTriggers.sorted(),
            copingActions = state.selectedCopingActions.sorted(),
            medicationTaken = state.medicationTaken,
            note = state.note.trim(),
            tags = state.tags
        )
        val payload = RecordTemplateService.payload(from = draft)
        viewModelScope.launch {
            val sortOrder = templateStore.load().count { it.kind == RecordTemplateKind.ANXIETY_EPISODE }
            templateStore.upsert(
                RecordTemplateService.makeTemplate(name, RecordTemplateKind.ANXIETY_EPISODE, payload, sortOrder)
            )
        }
    }
}
