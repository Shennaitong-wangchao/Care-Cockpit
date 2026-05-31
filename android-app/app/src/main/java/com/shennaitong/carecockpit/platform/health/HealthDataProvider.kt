package com.shennaitong.carecockpit.platform.health

import java.time.Instant

// Platform 健康数据适配器抽象（WS-0.3 / AD1）。
// Service 层只依赖本接口，真实 Health Connect 接入在 Wave 1，能力缺失时注入 NoopHealthDataProvider 优雅降级（R12）。
// 命名与签名与 iOS HealthDataProviding 协议逐一对齐（契约 §5），保证双端行为一致（R9）。

// 健康数据授权状态。与 iOS HealthAuthStatus 枚举同名同序。
enum class HealthAuthStatus {
    notDetermined, // 尚未询问
    authorized,    // 已授权
    denied,        // 被拒绝
    unavailable    // 设备/系统不支持（如未安装 Health Connect）
}

// 从健康库读出的睡眠样本（平台无关的中间表示）。
// Wave 1 由 Repository 映射成 domain SleepSession(source=healthImport)，externalId 作去重键（AD3）。
data class ImportedSleepSample(
    val externalId: String,   // 健康数据原始唯一 ID，去重键
    val start: Instant,       // 睡眠开始时间
    val end: Instant,         // 睡眠结束时间
    val sourceApp: String?    // 来源 App 标识（可空）
)

// 健康数据读取抽象。所有方法挂起，便于 Wave 1 的真实异步实现。
interface HealthDataProvider {
    // 当前设备/系统是否具备读取健康数据的能力（如已安装 Health Connect）。
    fun isAvailable(): Boolean

    // 查询当前授权状态，不触发系统弹窗。
    suspend fun authorizationStatus(): HealthAuthStatus

    // 主动请求授权，返回是否最终获得授权。
    suspend fun requestAuthorization(): Boolean

    // 读取自 since 起的睡眠样本。未授权/不可用应返回空列表，不抛异常（守 R12）。
    suspend fun readSleepSessions(since: Instant): List<ImportedSleepSample>
}
