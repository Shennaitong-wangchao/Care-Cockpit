import Foundation
import SwiftData

// MARK: - A1 睡眠导入落库适配器（串联 HealthDataProviding → SleepImportService → ModelContext）
// 兑现 SleepImporting.swift 里 X2 数据源中心留下的 TODO(A1)：
// 数据源中心只依赖 SleepImporting 协议触发「立即同步」，本类是其真实实现。
//
// 职责边界：
// - 读：通过注入的 HealthDataProviding 只读健康库（R1/R2，绝不回写）。
// - 决策：交给纯逻辑 SleepImportService.resolve（去重/手录重叠/归日复用，单测覆盖）。
// - 落库：把决策应用到注入的 ModelContext（新增 insert / 更新原对象 / 跳过不动）。
// - 降级：能力缺失/未授权/读出错 → 返回对应降级 outcome，纯手录不受影响（R12）。
//
// 本类很薄、含 IO（HealthKit + SwiftData），核心可测逻辑都在 SleepImportService；
// 这里只做协议适配与计数汇总，不重复去重规则。
struct HealthKitSleepImporter: SleepImporting {
    private let provider: HealthDataProviding
    /// 增量同步回看窗口：每次同步读取最近这段时间的睡眠（默认 30 天），靠 externalId 幂等去重。
    private let lookback: TimeInterval
    private let now: () -> Date

    init(
        provider: HealthDataProviding = HealthKitSleepProvider(),
        lookback: TimeInterval = 30 * 24 * 60 * 60,
        now: @escaping () -> Date = Date.init
    ) {
        self.provider = provider
        self.lookback = lookback
        self.now = now
    }

    func runImport(existingSessions: [SleepSession], into context: ModelContext) async -> SleepImportOutcome {
        // 能力缺失 → 降级（设备不支持 / 无健康框架）。
        guard provider.isAvailable() else { return .unavailable }

        // 授权态：明确被拒/不可用直接降级；notDetermined 仍尝试（读权限态不暴露，以能否读到为准）。
        let status = await provider.authorizationStatus()
        if status == .denied || status == .unavailable {
            return .notAuthorized
        }

        let current = now()
        let since = current.addingTimeInterval(-lookback)

        // 走收敛入口求解决策。importSleep 内部已吞掉读异常并降级为空决策，这里再据空与授权态区分提示。
        let decisions = await SleepImportService.importSleep(
            using: provider,
            existing: existingSessions,
            since: since,
            now: current
        )

        // 决策为空且尚未确定授权：很可能是用户在系统弹窗里没给读权限 → 给「未授权」引导而非「成功导入 0 条」。
        if decisions.isEmpty && status == .notDetermined {
            return .notAuthorized
        }

        var summary = SleepImportSummary()
        // 现有导入记录按 id 索引，供「更新」决策定位原对象。
        let byID = Dictionary(existingSessions.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })

        for decision in decisions {
            switch decision {
            case .insert(let sample):
                context.insert(SleepImportService.makeSession(from: sample, now: current))
                summary.added += 1
            case .update(let existingID, let sample):
                if let session = byID[existingID] {
                    SleepImportService.applyUpdate(to: session, with: sample, now: current)
                    summary.updated += 1
                } else {
                    // 理论上不该发生（决策由同一份 existing 求得）；兜底当新增，保证不丢数据。
                    context.insert(SleepImportService.makeSession(from: sample, now: current))
                    summary.added += 1
                }
            case .skip:
                summary.skipped += 1
            }
        }

        if summary.didChangeData {
            do {
                try context.save()
            } catch {
                return .failed(message: "睡眠数据保存失败，请稍后再试。")
            }
        }

        return .completed(summary)
    }
}
