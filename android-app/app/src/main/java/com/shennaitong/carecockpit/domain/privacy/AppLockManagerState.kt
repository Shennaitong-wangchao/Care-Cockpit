package com.shennaitong.carecockpit.domain.privacy

// 隐私锁 UI 状态（对应 iOS AppLockManager 的 @Published 字段）。由 RootViewModel 持有。
data class AppLockManagerState(
    val isUnlocked: Boolean = false,
    val isAuthenticating: Boolean = false,
    val errorMessage: String? = null
)
