import Foundation
import Observation

// 全局深链路由（WS-4.3 / WS-4.4）。
// 职责：把「外部触发的意图」（Widget 点击的深链、App Intents 落成的草稿入口）汇聚成一个待处理状态，
// 由 UI 层（MainTabView）在合适时机消费并弹出对应表单 / 危机界面。
// 设计原则：
// - 纯状态容器，不持有 ModelContext、不直接落库（A3/A5 铁律：用户确认才落库，这里只负责「打开表单」）。
// - @MainActor + @Observable，供 SwiftUI 观察；从 App Intent 的 perform() 里跨 actor 调用要走 MainActor。
@MainActor
@Observable
final class AppRouter {
    // 当前待处理的深链；UI 消费后置回 nil，避免重复触发。
    var pendingLink: DeepLink?

    // 进程内单例：App Intents 的 perform() 没有 SwiftUI 环境注入，只能拿这个共享实例。
    // 主 App 与 Widget 不共享内存，这个单例只在主 App 进程内有效（Widget 通过 URL 投递，不依赖它）。
    static let shared = AppRouter()

    init() {}

    // 由 onOpenURL（Widget 深链）调用：解析 URL → 设置待处理深链。无法识别则忽略（R12）。
    func handle(url: URL) {
        guard let link = DeepLink(url: url) else { return }
        pendingLink = link
    }

    // 由 App Intents（Siri）直接调用：跳过 URL，直接投递深链。
    func route(to link: DeepLink) {
        pendingLink = link
    }

    // UI 消费后调用，清空状态。
    func consume() {
        pendingLink = nil
    }
}
