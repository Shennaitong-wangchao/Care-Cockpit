import Foundation

// MARK: - 健康数据降级实现（WS-0.3 / R12）
// 当设备不支持健康数据、用户未开启该功能，或处于无健康框架的运行环境时，
// 注入此 Noop 实现作为默认依赖：始终表现为「不可用」，read 返回空，保证不崩、不空屏。
// Wave 1 接入 HealthKit 后，会在能力可用时切换为真实实现，能力缺失时仍回退到本类。

struct NoopHealthDataProvider: HealthDataProviding {
    init() {}

    /// 降级实现永远不可用。
    func isAvailable() -> Bool { false }

    /// 不可用时授权状态恒为 unavailable。
    func authorizationStatus() async -> HealthAuthStatus { .unavailable }

    /// 不可用时无法授权，恒返回 false。
    func requestAuthorization() async -> Bool { false }

    /// 不可用时无数据可读，返回空数组（不抛错，让上层回退到纯手录路径）。
    func readSleepSessions(since: Date) async throws -> [ImportedSleepSample] { [] }
}
