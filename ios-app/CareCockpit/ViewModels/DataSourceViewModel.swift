import Foundation
import SwiftData
import SwiftUI

// MARK: - 数据源与权限中心 ViewModel（X2，契约 §2）
//
// 管：睡眠数据「手动/自动导入」占比、健康接入开关（绑 healthDataConsent.sleep）、
// 系统权限状态、立即同步、删除所有导入数据。
//
// 红线落点：
// - R1/R2 健康导入只落本机、不外传；本类不发起任何出站网络请求。
// - R12 能力缺失/未授权时优雅降级：provider 默认注入降级实现，UI 给一句话引导，纯手录不受影响。
// - 同意流（§1.3）：开启 → 先看一屏说明 → 系统权限弹窗 → 授权成功才写 consent.sleep=true。
//
// 依赖通过初始化注入，默认是降级实现（NoopHealthDataProvider / UnavailableSleepImporter），
// 这样无健康能力时可独立运行，也便于用 fake 注入做单测（R11）。

@Observable
final class DataSourceViewModel {

    // MARK: 睡眠来源占比统计

    /// 睡眠记录按来源拆分的计数，供面板展示「手动 N 条 / 自动导入 M 条」。
    struct SleepSourceBreakdown: Equatable {
        var manualCount: Int
        var importedCount: Int

        var total: Int { manualCount + importedCount }

        /// 自动导入占比（0...1）；无数据时为 0。
        var importedFraction: Double {
            total == 0 ? 0 : Double(importedCount) / Double(total)
        }

        /// 从全部睡眠记录算出来源拆分（纯函数，便于单测）。
        static func make(from sessions: [SleepSession]) -> SleepSourceBreakdown {
            var manual = 0
            var imported = 0
            for session in sessions {
                switch session.source {
                case .manual:
                    manual += 1
                case .healthImport:
                    imported += 1
                }
            }
            return SleepSourceBreakdown(manualCount: manual, importedCount: imported)
        }
    }

    // MARK: 注入依赖

    private let provider: HealthDataProviding
    private let importer: SleepImporting

    // MARK: 可观察状态

    /// 当前系统授权状态（异步刷新）。
    var authStatus: HealthAuthStatus = .notDetermined
    /// 健康能力是否可用（设备支持 + 框架可用）。
    var isHealthAvailable: Bool = false
    /// 是否正在执行一次导入（驱动「立即同步」按钮的 loading 态）。
    var isSyncing: Bool = false
    /// 是否正在请求授权（同意流进行中）。
    var isRequestingAuthorization: Bool = false
    /// 操作结果提示（成功/降级/失败），由 UI 展示后清除。
    var resultMessage: ResultMessage?

    /// 是否正在展示「开启前一屏说明」（同意流第 2 步）。
    var isShowingConsentExplanation: Bool = false
    /// 是否正在展示「删除所有导入数据」二次确认。
    var isShowingDeleteConfirmation: Bool = false

    init(
        provider: HealthDataProviding = NoopHealthDataProvider(),
        importer: SleepImporting = UnavailableSleepImporter()
    ) {
        self.provider = provider
        self.importer = importer
    }

    // MARK: 权限状态展示

    /// 授权状态的中文展示文案。
    var authStatusText: String {
        switch authStatus {
        case .notDetermined:
            return "未询问"
        case .authorized:
            return "已授权读取"
        case .denied:
            return "已拒绝"
        case .unavailable:
            return "此设备不支持"
        }
    }

    /// 刷新能力与授权状态（进入页面、回到前台时调用）。
    func refreshStatus() async {
        isHealthAvailable = provider.isAvailable()
        authStatus = await provider.authorizationStatus()
    }

    // MARK: 同意开关（绑定 healthDataConsent.sleep）

    /// 面板上「睡眠接入」开关的目标值变化处理。
    /// - 打开：不直接写开关，先弹一屏说明（§1.3 第 2 步），授权成功后才真正写入。
    /// - 关闭：立即写 consent.sleep=false（不删已导入数据，删除是另一个显式操作）。
    func onToggleSleepConsent(to enabled: Bool, settings: AppSettings, context: ModelContext) {
        if enabled {
            // 能力缺失时不进入同意流，直接给降级引导，开关保持关闭。
            guard provider.isAvailable() else {
                resultMessage = ResultMessage(
                    text: "这台设备暂时读不到系统里的睡眠数据，你仍然可以手动记录睡眠。",
                    kind: .notice
                )
                return
            }
            isShowingConsentExplanation = true
        } else {
            setSleepConsent(false, settings: settings, context: context)
        }
    }

    /// 用户在说明屏点「继续」：触发系统权限弹窗，授权成功才写开关。
    func confirmEnableSleepConsent(settings: AppSettings, context: ModelContext) async {
        isShowingConsentExplanation = false
        isRequestingAuthorization = true
        defer { isRequestingAuthorization = false }

        let granted = await provider.requestAuthorization()
        authStatus = await provider.authorizationStatus()

        if granted {
            setSleepConsent(true, settings: settings, context: context)
            resultMessage = ResultMessage(text: "已开启睡眠接入，可以点「立即同步」试试。", kind: .success)
        } else {
            // 被拒/失败 → 降级，开关保持关闭，纯手录不受影响（R12）。
            setSleepConsent(false, settings: settings, context: context)
            resultMessage = ResultMessage(
                text: "还没拿到读取睡眠数据的授权。你可以在系统「健康」里授权，或继续手动记录。",
                kind: .notice
            )
        }
    }

    /// 用户在说明屏点「取消」：什么都不做，开关回到关闭。
    func cancelEnableSleepConsent() {
        isShowingConsentExplanation = false
    }

    /// 写入 consent.sleep 并持久化。
    private func setSleepConsent(_ enabled: Bool, settings: AppSettings, context: ModelContext) {
        var consent = settings.healthDataConsent
        consent.sleep = enabled
        settings.healthDataConsent = consent
        settings.updatedAt = Date()
        saveContext(context)
    }

    // MARK: 立即同步

    /// 手动触发一次导入。读 provider → 实现方做去重/归日/重叠决策 → 落库（只落本机，不外传）。
    func syncNow(existingSessions: [SleepSession], context: ModelContext) async {
        guard !isSyncing else { return }
        isSyncing = true
        defer { isSyncing = false }

        let outcome = await importer.runImport(existingSessions: existingSessions, into: context)
        await refreshStatus()
        resultMessage = Self.message(for: outcome)
    }

    /// 把导入结果映射成给用户看的一句话（含降级语）。
    static func message(for outcome: SleepImportOutcome) -> ResultMessage {
        switch outcome {
        case let .completed(summary):
            if summary.didChangeData {
                return ResultMessage(
                    text: "同步完成：新增 \(summary.added) 条，更新 \(summary.updated) 条，跳过 \(summary.skipped) 条。",
                    kind: .success
                )
            } else {
                return ResultMessage(text: "已经是最新的了，没有需要导入的新睡眠数据。", kind: .notice)
            }
        case .unavailable:
            return ResultMessage(
                text: "这台设备暂时读不到系统里的睡眠数据，你仍然可以手动记录睡眠。",
                kind: .notice
            )
        case .notAuthorized:
            return ResultMessage(
                text: "还没拿到读取睡眠数据的授权。你可以在系统「健康」里授权，或继续手动记录。",
                kind: .notice
            )
        case let .failed(message):
            return ResultMessage(text: "同步没成功：\(message)", kind: .error)
        }
    }

    // MARK: 删除所有导入数据

    /// 删除全部 source=healthImport 的睡眠记录；手录（source=manual）一条不动。
    /// 二次确认在 UI 侧用 alert 完成，这里执行实际删除。
    func deleteAllImportedData(sessions: [SleepSession], context: ModelContext) {
        let imported = sessions.filter { $0.source == .healthImport }
        guard !imported.isEmpty else {
            resultMessage = ResultMessage(text: "目前没有自动导入的睡眠数据。", kind: .notice)
            return
        }
        imported.forEach(context.delete)
        saveContext(context)
        resultMessage = ResultMessage(text: "已删除 \(imported.count) 条自动导入的睡眠数据，手动记录不受影响。", kind: .success)
    }

    // MARK: 工具

    private func saveContext(_ context: ModelContext) {
        do {
            try context.saveWithFeedback()
        } catch {
            resultMessage = ResultMessage(text: "保存失败了：\(error.localizedDescription)", kind: .error)
        }
    }
}
