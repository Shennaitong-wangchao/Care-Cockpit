package com.shennaitong.carecockpit.ui.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.di.EntitlementManager
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.privacy.AppLifecyclePhase
import com.shennaitong.carecockpit.domain.privacy.AppLockManagerState
import com.shennaitong.carecockpit.domain.privacy.AppLockPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

// 对应 iOS RootView 的状态编排：onboarding gate、隐私锁 gate、隐私遮罩、首次写入 AppSettings、bootstrap。
@HiltViewModel
class RootViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val entitlementManager: EntitlementManager
) : ViewModel() {

    val settings: StateFlow<AppSettings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _lockState = MutableStateFlow(AppLockManagerState())
    val lockState: StateFlow<AppLockManagerState> = _lockState.asStateFlow()

    private val _privacyShieldVisible = MutableStateFlow(false)
    val privacyShieldVisible: StateFlow<Boolean> = _privacyShieldVisible.asStateFlow()

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            entitlementManager.bootstrap()
            ensureSettings()
        }
    }

    // 对应 iOS ensureSettings：无设置时插入一条默认 AppSettings。
    private suspend fun ensureSettings() {
        if (repository.getSettings() == null) {
            repository.upsertSettings(AppSettings())
        }
    }

    fun onUnlocked() {
        _lockState.value = _lockState.value.copy(isUnlocked = true, isAuthenticating = false, errorMessage = null)
    }

    fun onAuthError(message: String?) {
        _lockState.value = _lockState.value.copy(isUnlocked = false, isAuthenticating = false, errorMessage = message)
    }

    fun setAuthenticating(value: Boolean) {
        _lockState.value = _lockState.value.copy(isAuthenticating = value)
    }

    // 生命周期变化时按策略锁定并控制隐私遮罩（对应 iOS onChange(of: scenePhase)）。
    fun onLifecyclePhaseChanged(phase: AppLifecyclePhase) {
        val lockEnabled = settings.value?.isAppLockEnabled == true
        if (AppLockPolicy.shouldLock(phase, lockEnabled)) {
            _lockState.value = _lockState.value.copy(isUnlocked = false)
        }
        _privacyShieldVisible.value = AppLockPolicy.shouldShowPrivacyShield(phase, lockEnabled)
    }

    // 接受 onboarding：写入 hasAcceptedDisclaimer = true。
    fun acceptDisclaimer() {
        viewModelScope.launch {
            val current = repository.getSettings() ?: AppSettings()
            repository.upsertSettings(current.copy(hasAcceptedDisclaimer = true, updatedAt = java.time.Instant.now()))
        }
    }
}
