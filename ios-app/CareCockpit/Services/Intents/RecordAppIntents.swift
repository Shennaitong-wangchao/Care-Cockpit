import AppIntents
import Foundation

// WS-4.4 A5：App Intents / 快捷指令。
// 「记一次发作」「记一次用药」可被 Siri / 快捷指令触发。
// 铁律对齐：
// - 不静默落库。Intent 只把用户「带到对应记录表单的草稿」，由用户在 App 内确认保存（A3/A5 契约 + R8 不替用户决策）。
// - openAppWhenRun = true：打开 App 并通过 AppRouter 投递深链，复用现有表单逻辑，零重复落库代码。
// - 能力缺失/被拒不影响主流程：App Intents 注册失败只是少了 Siri 入口，主 App 照常构建运行（R12）。

// 记一次焦虑发作：打开 App → 弹出新增焦虑发作表单草稿。
struct LogAnxietyEpisodeIntent: AppIntent {
    static var title: LocalizedStringResource = "记一次发作"
    static var description = IntentDescription("打开 Care Cockpit 并开始记录一次焦虑/惊恐发作，由你确认后保存。")
    // 需要前台打开 App 才能进入表单（落草稿要用户确认，不后台静默写入）。
    static var openAppWhenRun: Bool = true

    @MainActor
    func perform() async throws -> some IntentResult {
        AppRouter.shared.route(to: .newAnxietyEpisode)
        return .result()
    }
}

// 记一次用药：打开 App → 弹出新增用药表单草稿。
struct LogMedicationIntent: AppIntent {
    static var title: LocalizedStringResource = "记一次用药"
    static var description = IntentDescription("打开 Care Cockpit 并开始记录一次用药，由你确认后保存。只记录事实，不提供用药建议。")
    static var openAppWhenRun: Bool = true

    @MainActor
    func perform() async throws -> some IntentResult {
        AppRouter.shared.route(to: .newMedicationLog)
        return .result()
    }
}

// 打开求助界面：直达危机界面（D2/R7）。Siri 也能一句话触达急救/安全计划。
struct OpenCrisisIntent: AppIntent {
    static var title: LocalizedStringResource = "需要帮助"
    static var description = IntentDescription("立刻打开 Care Cockpit 的求助界面：急救号码、紧急联系人和你的安全计划。")
    static var openAppWhenRun: Bool = true

    @MainActor
    func perform() async throws -> some IntentResult {
        AppRouter.shared.route(to: .crisis)
        return .result()
    }
}

// Siri 短语注册。短语必须包含 .applicationName 占位，系统据此匹配。
struct CareCockpitShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: LogAnxietyEpisodeIntent(),
            phrases: [
                "用 \(.applicationName) 记一次发作",
                "在 \(.applicationName) 记录焦虑发作"
            ],
            shortTitle: "记一次发作",
            systemImageName: "waveform.path.ecg"
        )
        AppShortcut(
            intent: LogMedicationIntent(),
            phrases: [
                "用 \(.applicationName) 记一次用药",
                "在 \(.applicationName) 记录用药"
            ],
            shortTitle: "记一次用药",
            systemImageName: "pills"
        )
        AppShortcut(
            intent: OpenCrisisIntent(),
            phrases: [
                "打开 \(.applicationName) 求助",
                "在 \(.applicationName) 需要帮助"
            ],
            shortTitle: "需要帮助",
            systemImageName: "lifepreserver.fill"
        )
    }
}
