import Foundation

// MARK: - 健康数据适配器抽象（WS-0.3 / AD1）
// Platform 层适配器：Service 层只依赖此 protocol，不直接触碰 HealthKit。
// 本波不接真实健康框架（HealthKit 是 Wave 1 的事），这里只定稿接口 + 类型，
// 配合 NoopHealthDataProvider 做能力缺失时的降级（守 R12）。
// 双端命名对齐 Android `HealthDataProvider`，方法签名见 WAVE0_CONTRACT §5。

/// 健康数据授权状态（双端枚举名对齐）。
enum HealthAuthStatus {
    /// 尚未询问授权。
    case notDetermined
    /// 已授权读取。
    case authorized
    /// 用户拒绝授权。
    case denied
    /// 设备/系统不支持健康数据（如降级实现、不支持的平台）。
    case unavailable
}

/// 从健康库读出的睡眠片段（Wave 1 再映射成 SleepSession）。
/// 只携带去重与归日所需的最小信息，不与本地模型耦合。
struct ImportedSleepSample: Equatable {
    /// 健康数据原始唯一 ID，作为导入去重键（对应 SleepSession.externalId）。
    let externalId: String
    /// 睡眠开始时间。
    let start: Date
    /// 睡眠结束（醒来）时间。
    let end: Date
    /// 来源 App 标识（如 Apple Watch、第三方睡眠 App），可空。
    let sourceApp: String?

    init(externalId: String, start: Date, end: Date, sourceApp: String? = nil) {
        self.externalId = externalId
        self.start = start
        self.end = end
        self.sourceApp = sourceApp
    }
}

/// 健康数据读取适配器协议。实现方负责与具体平台框架对接，Service 层只面向此抽象编程。
protocol HealthDataProviding {
    /// 当前设备/系统是否支持健康数据读取。
    func isAvailable() -> Bool

    /// 查询当前授权状态。
    func authorizationStatus() async -> HealthAuthStatus

    /// 发起授权请求，返回是否最终获得授权。
    func requestAuthorization() async -> Bool

    /// 读取自 `since` 起的睡眠片段。未授权/不可用时由实现决定抛错或返回空。
    func readSleepSessions(since: Date) async throws -> [ImportedSleepSample]
}
