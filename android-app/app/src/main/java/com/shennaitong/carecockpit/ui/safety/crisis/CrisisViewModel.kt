package com.shennaitong.carecockpit.ui.safety.crisis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.service.CrisisDialService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

// 危机界面 UI 状态（服务 D1/D4）。一屏直达，永远把「立即联系医生/急救」置顶（R7）。
// 紧急联系人来自 AppSettings.emergencyContact*（与安全计划共用，契约 D3），
// 安全卡来自 SafetyCard（D5），离线急救卡来自 EmergencyInfoCard（D6）。
data class CrisisUiState(
    // 紧急联系人姓名/电话，可空。号码缺失时 UI 走引导去填，不崩（R12）。
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    // 多张安全卡，按 sortOrder 已在 DAO 排序。
    val safetyCards: List<SafetyCard> = emptyList(),
    // 离线急救信息卡（通常一张）。取最新一张展示。
    val emergencyInfoCard: EmergencyInfoCard? = null,
    val isLoading: Boolean = true
) {
    // 是否有可拨打的紧急联系人电话（清洗后非空）。决定快拨按钮是「拨打」还是「去填写」。
    val hasEmergencyContactPhone: Boolean
        get() = CrisisDialService.sanitizedPhone(emergencyContactPhone) != null

    // 离线急救卡是否有可展示内容。
    val hasEmergencyInfo: Boolean
        get() = emergencyInfoCard?.isEmpty == false
}

/**
 * 危机界面 ViewModel。聚合「紧急联系人 / 安全卡 / 离线急救卡」三条流，喂给一屏危机视图。
 * 自身不直接拨号，只把快拨意图转成 CrisisDialService.Action 交给 UI 层用 Intent 执行（守 R12 可测、缺号不崩）。
 * 对应 iOS CrisisView 的数据装配逻辑。
 */
@HiltViewModel
class CrisisViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    val uiState: StateFlow<CrisisUiState> = combine(
        repository.settings,
        repository.safetyCards,
        repository.emergencyInfoCards
    ) { settings, cards, infoCards ->
        CrisisUiState(
            emergencyContactName = settings?.emergencyContactName,
            emergencyContactPhone = settings?.emergencyContactPhone,
            safetyCards = cards,
            // 取最新更新的一张离线急救卡（DAO 已按 updatedAt DESC 排序，取第一张非空者）。
            emergencyInfoCard = infoCards.firstOrNull { !it.isEmpty } ?: infoCards.firstOrNull(),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CrisisUiState()
    )

    // ---- 快拨动作构造（交给 UI 层执行 Intent）----

    // 立即拨打急救号码（固定 120，永远置顶，R7）。
    fun emergencyServiceAction(): CrisisDialService.Action =
        CrisisDialService.emergencyServiceAction()

    // 拨打紧急联系人。号码缺失返回 MissingNumber，UI 引导去填。
    fun callContactAction(): CrisisDialService.Action =
        CrisisDialService.callAction(uiState.value.emergencyContactPhone)

    // 给紧急联系人发预填求助短信。号码缺失返回 MissingNumber。
    fun messageContactAction(): CrisisDialService.Action =
        CrisisDialService.messageAction(uiState.value.emergencyContactPhone)
}
