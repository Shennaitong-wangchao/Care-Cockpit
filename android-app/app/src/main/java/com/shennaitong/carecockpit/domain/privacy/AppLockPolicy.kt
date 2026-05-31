package com.shennaitong.carecockpit.domain.privacy

// 对应 iOS Services/Privacy/AppLockPolicy.swift。
// iOS 用 ScenePhase；Android 侧映射到生命周期：App 进入后台/不活跃时锁定并显示隐私遮罩。
// 这里抽象出与平台无关的判定，供 MainActivity 的 lifecycle 观察调用。
enum class AppLifecyclePhase { ACTIVE, INACTIVE, BACKGROUND }

object AppLockPolicy {
    fun shouldLock(phase: AppLifecyclePhase, isLockEnabled: Boolean): Boolean {
        if (!isLockEnabled) return false
        return phase == AppLifecyclePhase.INACTIVE || phase == AppLifecyclePhase.BACKGROUND
    }

    fun shouldShowPrivacyShield(phase: AppLifecyclePhase, isLockEnabled: Boolean): Boolean {
        if (!isLockEnabled) return false
        return phase == AppLifecyclePhase.INACTIVE || phase == AppLifecyclePhase.BACKGROUND
    }
}
