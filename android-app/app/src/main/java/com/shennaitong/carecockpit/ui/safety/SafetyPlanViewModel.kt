package com.shennaitong.carecockpit.ui.safety

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.data.preferences.SafetyPlanStore
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import com.shennaitong.carecockpit.export.FileExportService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * 安全计划页 ViewModel，对应 iOS SafetyPlanView 里的 @State plan / redactionOptions。
 * 启动时从 SafetyPlanStore 读取已存计划，编辑过程中只改内存状态，
 * 调 save() 时写回 updatedAt 并持久化（对应 iOS save() 与 onDisappear 兜底保存）。
 */
@HiltViewModel
class SafetyPlanViewModel @Inject constructor(
    private val safetyPlanStore: SafetyPlanStore,
    private val fileExportService: FileExportService
) : ViewModel() {

    // 页面状态：当前计划 + 分享脱敏开关（对应 iOS plan / redactionOptions.hidesEmergencyPhone）。
    data class UiState(
        val plan: SafetyPlanDTO = SafetyPlanDTO(),
        val redactionOptions: ExportRedactionOptions =
            ExportRedactionOptions(hidesEmergencyPhone = false)
    ) {
        // 导出文本，对应 iOS 计算属性 exportText。
        val exportText: String
            get() = plan.exportText(redactionOptions)
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        // 一次性读取已存计划填充，对应 iOS SafetyPlanStore.load()。
        viewModelScope.launch {
            val loaded = safetyPlanStore.load()
            _uiState.update { it.copy(plan = loaded) }
        }
    }

    // ---- 9 个文本字段编辑（逐字对照 iOS TextField 绑定）----

    fun onEmergencyContactNameChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(emergencyContactName = value)) }

    fun onEmergencyContactPhoneChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(emergencyContactPhone = value)) }

    fun onDoctorOrHospitalNoteChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(doctorOrHospitalNote = value)) }

    fun onNeededHelpDuringAnxietyChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(neededHelpDuringAnxiety = value)) }

    fun onHelpfulCalmingActionsChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(helpfulCalmingActions = value)) }

    fun onUnwantedActionsChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(unwantedActions = value)) }

    fun onUrgentContactSignalsChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(urgentContactSignals = value)) }

    fun onGroundingStepsChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(groundingSteps = value)) }

    fun onSafetySentenceChange(value: String) =
        _uiState.update { it.copy(plan = it.plan.copy(safetySentence = value)) }

    // 分享脱敏开关：是否隐藏紧急联系人电话，对应 iOS Toggle 绑定 redactionOptions.hidesEmergencyPhone。
    fun onHidesEmergencyPhoneChange(value: Boolean) =
        _uiState.update {
            it.copy(redactionOptions = it.redactionOptions.copy(hidesEmergencyPhone = value))
        }

    /**
     * 保存当前计划：写入 updatedAt 并持久化到 SafetyPlanStore。
     * 对应 iOS save()：plan.updatedAt = Date(); SafetyPlanStore.save(plan)。
     */
    fun save() {
        viewModelScope.launch {
            val saved = _uiState.value.plan.copy(updatedAt = Instant.now())
            _uiState.update { it.copy(plan = saved) }
            safetyPlanStore.save(saved)
        }
    }

    // 构造分享文本 Intent，对应 iOS ShareLink(item: exportText)。
    fun buildShareIntent(): Intent =
        fileExportService.shareText(_uiState.value.exportText)
}
