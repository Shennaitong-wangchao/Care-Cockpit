package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.privacy.AppLifecyclePhase
import com.shennaitong.carecockpit.domain.privacy.AppLockPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 迁移自 iOS CareCockpitTests/AppLockPolicyTests.swift。
// iOS 的 ScenePhase 在 Android 侧映射为 AppLifecyclePhase(ACTIVE/INACTIVE/BACKGROUND)。
class AppLockPolicyTest {

    // 启用锁定且处于 INACTIVE 时：应锁定并显示隐私遮罩。
    @Test
    fun lockPolicyLocksWhenInactiveAndEnabled() {
        assertTrue(
            AppLockPolicy.shouldLock(
                phase = AppLifecyclePhase.INACTIVE,
                isLockEnabled = true
            )
        )
        assertTrue(
            AppLockPolicy.shouldShowPrivacyShield(
                phase = AppLifecyclePhase.INACTIVE,
                isLockEnabled = true
            )
        )
    }

    // 未启用锁定时：即便处于 BACKGROUND 也不锁定、不显示遮罩。
    @Test
    fun lockPolicyDoesNotLockWhenDisabled() {
        assertFalse(
            AppLockPolicy.shouldLock(
                phase = AppLifecyclePhase.BACKGROUND,
                isLockEnabled = false
            )
        )
        assertFalse(
            AppLockPolicy.shouldShowPrivacyShield(
                phase = AppLifecyclePhase.BACKGROUND,
                isLockEnabled = false
            )
        )
    }
}
