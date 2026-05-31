package com.shennaitong.carecockpit.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.privacy.BiometricAuthenticator
import com.shennaitong.carecockpit.ui.lock.LockScreen
import com.shennaitong.carecockpit.ui.lock.PrivacyShieldScreen
import com.shennaitong.carecockpit.ui.navigation.MainScaffold
import com.shennaitong.carecockpit.ui.onboarding.OnboardingScreen

// 对应 iOS RootView：根据 onboarding/锁屏状态决定显示哪一层，并叠加隐私遮罩。
@Composable
fun RootScreen(viewModel: RootViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()
    val privacyShieldVisible by viewModel.privacyShieldVisible.collectAsStateWithLifecycle()

    val hasAcceptedDisclaimer = settings?.hasAcceptedDisclaimer ?: false
    val isAppLockEnabled = settings?.isAppLockEnabled == true

    when {
        // 未接受医疗边界说明 → Onboarding。
        !hasAcceptedDisclaimer -> {
            OnboardingScreen(onAccept = { viewModel.acceptDisclaimer() })
        }
        // 开启隐私锁且未解锁 → 锁屏。
        isAppLockEnabled && !lockState.isUnlocked -> {
            LockScreen(onUnlocked = { viewModel.onUnlocked() })
        }
        // 正常主界面。
        else -> {
            MainScaffold()
        }
    }

    // 进入后台/不活跃时叠加隐私遮罩（对应 iOS PrivacyShieldView overlay）。
    if (privacyShieldVisible) {
        PrivacyShieldScreen()
    }
}
