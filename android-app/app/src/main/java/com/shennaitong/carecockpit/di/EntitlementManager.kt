package com.shennaitong.carecockpit.di

import com.shennaitong.carecockpit.data.preferences.EntitlementStore
import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import javax.inject.Singleton

// 对应 iOS Services/Entitlement/EntitlementManager.swift。
// 未来所有付费 gate 的唯一入口。本期纯地基：默认全解锁，不收费、不锁功能。
// 接计费时只改 isUnlocked / isPro 的实现，调用点不变。
@Singleton
class EntitlementManager @Inject constructor(
    private val store: EntitlementStore
) {
    // 只有「用得越久越值钱的增量便利/洞察」才会进这个枚举。核心记录与导出永远不在这里。
    enum class Feature { ADVANCED_TRENDS, DOCTOR_VISIT_PACKET_PDF, WEEKLY_REVIEW, REMINDERS }

    @Volatile var isPro: Boolean = false
        private set

    @Volatile var isGrandfathered: Boolean = false
        private set

    // 本期恒为 true（无人付费 + 不锁功能）。语义入口先立好，接计费时改这里的实现。
    fun isUnlocked(feature: Feature): Boolean = true

    // 启动时调用：种下首装时间（老用户识别用），载入 grandfather 标记。
    suspend fun bootstrap() {
        store.recordInstallDateIfNeeded()
        isGrandfathered = store.isGrandfathered()
    }
}
