import Foundation

// 深链定义（WS-4.3 / WS-4.4 共享单一事实源）。
// - Widget 用 widgetURL/Link 把这些 URL 交给宿主 App，WidgetKit 直接投递到 App 的 onOpenURL，
//   因此**不需要**在 Info.plist 注册自定义 URL scheme（CFBundleURLTypes），规避 GENERATE_INFOPLIST_FILE 下难配置的问题。
// - App Intents（Siri 快捷指令）直接用 DeepLink 驱动 AppRouter，不经过 URL。
// 本文件同时编入主 App 与 Widget extension 两个 target，保证两端路由口径逐字一致（R9）。
enum DeepLink: String, Equatable, CaseIterable {
    case newAnxietyEpisode = "episode"     // A4：快记一次焦虑发作
    case newMedicationLog = "medication"   // A4：快记一次用药
    case newDailyCheckIn = "checkin"       // A4：快记今日状态
    case newSleepSession = "sleep"         // A4：快记睡眠
    case newStudyFriction = "friction"     // A4：快记启动困难
    case crisis = "crisis"                 // D2：直达危机界面（守 R7）

    static let scheme = "carecockpit"
    static let host = "open"

    // 编码为 carecockpit://open/<rawValue>，供 Widget 的 widgetURL/Link 使用。
    var url: URL {
        var components = URLComponents()
        components.scheme = Self.scheme
        components.host = Self.host
        components.path = "/\(rawValue)"
        // 理论上不会失败；兜底用一个语义清晰的回退 URL，绝不强解包崩溃（R12）。
        return components.url ?? URL(string: "\(Self.scheme)://\(Self.host)/\(rawValue)")!
    }

    // 从宿主 App 收到的 URL 解析回 DeepLink。无法识别返回 nil，调用方静默忽略，不崩（R12）。
    init?(url: URL) {
        guard url.scheme == Self.scheme, url.host == Self.host else { return nil }
        // path 形如 "/episode"，去掉前导斜杠后匹配 rawValue。
        let key = url.path.hasPrefix("/") ? String(url.path.dropFirst()) : url.path
        guard let link = DeepLink(rawValue: key) else { return nil }
        self = link
    }
}
