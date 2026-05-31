package com.shennaitong.carecockpit.platform.health

import java.time.Instant
import javax.inject.Inject

// 健康数据适配器的降级实现（R12）。
// 本波（Wave 0）不接真实 Health Connect，DI 默认注入本实现：
// 始终不可用、状态 unavailable、读取返回空列表，保证无健康能力时 App 不崩、不空屏。
// 对应 iOS NoopHealthDataProvider。
class NoopHealthDataProvider @Inject constructor() : HealthDataProvider {

    // 降级实现永远不可用。
    override fun isAvailable(): Boolean = false

    // 能力缺失 → 状态恒为 unavailable。
    override suspend fun authorizationStatus(): HealthAuthStatus = HealthAuthStatus.unavailable

    // 无可授权对象 → 请求授权恒失败。
    override suspend fun requestAuthorization(): Boolean = false

    // 无数据源 → 读取恒返回空列表（不抛异常，便于上层无分支降级）。
    override suspend fun readSleepSessions(since: Instant): List<ImportedSleepSample> = emptyList()
}
