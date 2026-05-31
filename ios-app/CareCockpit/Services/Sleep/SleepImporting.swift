import Foundation
import SwiftData

// MARK: - 睡眠导入注入点（X2 数据源中心 ↔ A1 SleepImportService 的解耦契约）
//
// 数据源中心（DataSourceView/ViewModel）只依赖此高层抽象，触发「立即同步」。
// 真正的去重/归日/重叠决策与落库由 A1 的 `SleepImportService` 实现（另一 workstream 在建，
// 见 WAVE1_CONTRACT §1.2）。本文件先定稿 UI 侧需要的最简接口 + 摘要类型 + 降级占位实现，
// 保证数据源中心可独立编译，不依赖尚未落地的符号。
//
// 红线：
// - R1/R2 健康导入只落本机、不外传；R12 能力缺失/未授权时优雅降级（占位实现即体现）。
// - importer 的实现方负责「只读健康库、绝不回写」，本协议不提供任何写健康库的能力。
//
// TODO(A1): SleepImportService 落地后，提供一个实现本协议的 adapter（内部串联
//   HealthDataProviding 读取 → SleepImportService 决策 → ModelContext 落库），
//   并在 DataSourceView 构造 ViewModel 时注入，替换默认的 UnavailableSleepImporter。

/// 一次导入的计数摘要（新增 / 更新 / 跳过），对齐 §1.2 的「新增/更新/跳过」决策口径。
struct SleepImportSummary: Equatable {
    /// 新增的睡眠记录数（本机此前无相同 externalId）。
    var added: Int
    /// 更新的睡眠记录数（同 externalId 幂等覆盖导入字段）。
    var updated: Int
    /// 跳过的片段数（与手录重叠让手录优先，或其他不导入的情况）。
    var skipped: Int

    init(added: Int = 0, updated: Int = 0, skipped: Int = 0) {
        self.added = added
        self.updated = updated
        self.skipped = skipped
    }

    /// 本次是否实际改动了本机数据（用于 UI 决定提示语气）。
    var didChangeData: Bool { added > 0 || updated > 0 }
}

/// 一次导入的结果。降级态（unavailable/notAuthorized）让数据源中心给出一句话引导，纯手录不受影响。
enum SleepImportOutcome: Equatable {
    /// 正常完成，带计数摘要。
    case completed(SleepImportSummary)
    /// 健康能力缺失（设备不支持 / 未安装健康框架）→ 降级。
    case unavailable
    /// 尚未授权或被拒绝 → 降级。
    case notAuthorized
    /// 读取或落库过程出错，携带可读原因（不外传，仅本地提示）。
    case failed(message: String)
}

/// 睡眠导入的高层入口。数据源中心调用此协议触发「立即同步」。
/// 实现方负责：读 provider → 去重/归日/重叠决策（SleepImportService）→ 落库，只读健康库不回写。
protocol SleepImporting {
    /// 执行一次睡眠导入。
    /// - Parameters:
    ///   - existingSessions: 当前本机全部睡眠记录，供实现做 externalId 去重与手录重叠判断。
    ///   - context: 落库用的 SwiftData 上下文。
    /// - Returns: 本次导入结果（含降级态）。
    func runImport(existingSessions: [SleepSession], into context: ModelContext) async -> SleepImportOutcome
}

/// 降级占位实现：健康能力未接入时的默认依赖，永远返回 unavailable、不触碰任何数据。
/// 对应 NoopHealthDataProvider 的角色，Wave 1 接入真实导入后由 adapter 替换。
struct UnavailableSleepImporter: SleepImporting {
    init() {}

    func runImport(existingSessions: [SleepSession], into context: ModelContext) async -> SleepImportOutcome {
        .unavailable
    }
}
