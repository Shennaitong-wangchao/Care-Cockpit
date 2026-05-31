package com.shennaitong.carecockpit.ui.safety.emergency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

// 离线急救信息卡编辑状态（服务 D6）。完全本地，危机时离线可用。
// 这是用户自己填的应急信息，不是医疗诊断或治疗建议（守 R5/R7）。
data class EmergencyInfoUiState(
    val card: EmergencyInfoCard = EmergencyInfoCard(),
    val isSaved: Boolean = false
)

/**
 * 离线急救信息卡 ViewModel。约定只维护一张卡（单例式）：
 * 启动时取已存的第一张，没有则新建空卡；编辑改内存，save() 写 updatedAt 并 upsert。
 * 对应 iOS EmergencyInfoCard 的单例编辑逻辑。
 */
@HiltViewModel
class EmergencyInfoViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmergencyInfoUiState())
    val uiState: StateFlow<EmergencyInfoUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // 取已存的第一张卡填充，没有则用默认空卡（保持同一 id 以便编辑覆盖）。
            val existing = repository.emergencyInfoCards.first().firstOrNull()
            if (existing != null) {
                _uiState.update { it.copy(card = existing) }
            }
        }
    }

    fun onMedicalHistoryChange(value: String) =
        _uiState.update { it.copy(card = it.card.copy(medicalHistory = value), isSaved = false) }

    fun onAllergiesChange(value: String) =
        _uiState.update { it.copy(card = it.card.copy(allergies = value), isSaved = false) }

    fun onCurrentMedicationsChange(value: String) =
        _uiState.update { it.copy(card = it.card.copy(currentMedications = value), isSaved = false) }

    fun onEmergencyContactNameChange(value: String) =
        _uiState.update { it.copy(card = it.card.copy(emergencyContactName = value), isSaved = false) }

    fun onEmergencyContactPhoneChange(value: String) =
        _uiState.update { it.copy(card = it.card.copy(emergencyContactPhone = value), isSaved = false) }

    // 保存：写入 updatedAt 并 upsert（按 id 覆盖，保证只有一张卡）。
    fun save() {
        viewModelScope.launch {
            val saved = _uiState.value.card.copy(updatedAt = Instant.now())
            repository.upsert(saved)
            _uiState.update { it.copy(card = saved, isSaved = true) }
        }
    }
}
