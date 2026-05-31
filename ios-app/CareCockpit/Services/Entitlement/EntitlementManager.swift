import Foundation
import SwiftUI

// 未来所有付费 gate 的唯一入口。本期是纯地基:默认全解锁,不收费、不锁任何功能。
// 接 StoreKit 时只改 isUnlocked / isPro 的实现,调用点不变。
@MainActor
final class EntitlementManager: ObservableObject {
    // 只有"用得越久越值钱的增量便利/洞察"才会进这个枚举。
    // 核心记录(增删改查)和数据导出永远不在这里,不受任何订阅状态影响。
    enum Feature {
        case advancedTrends
        case doctorVisitPacketPDF
        case weeklyReview
        case reminders
    }

    @Published private(set) var isPro: Bool = false
    @Published private(set) var isGrandfathered: Bool = false

    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    // 本期恒为 true(无人付费 + 不锁功能)。语义入口先立好,接 StoreKit 时改这里的实现,
    // 而不是去改散落在各 View 的调用点。届时:return isPro || isGrandfathered || feature.isFree
    func isUnlocked(_ feature: Feature) -> Bool {
        true
    }

    // 启动时调用:种下首装时间(老用户识别用),载入 grandfather 标记。
    func bootstrap(now: Date = Date()) {
        EntitlementStore.recordInstallDateIfNeeded(now: now, defaults: defaults)
        isGrandfathered = EntitlementStore.isGrandfathered(defaults: defaults)
    }
}
