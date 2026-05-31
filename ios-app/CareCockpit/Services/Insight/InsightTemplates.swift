import Foundation

// MARK: - 洞察文案模板表（医疗合规核心，双端共用）
// 来源：docs/INSIGHT_TEMPLATES.md。B 桶所有展示文字「只能」来自本表，引擎只填占位、绝不自由造句（R5）。
// 每条 zh 文案逐字抄自模板表（已过 MASTER_ROADMAP §6.3 审校）。en 为 Wave 5 双语预留。
// 改文案只改这里，两端同步渲染。占位符 {key} 与 INSIGHT_SPEC.md 的 params 键一一对应。
enum InsightTemplates {
    // 支持的渲染语言。本期主文案 zh-Hans；en 预留占位，Wave 5 填充。
    enum Language: String {
        case zh
        case en
    }

    // 单条模板的多语言文案。en 暂为 nil 表示尚未提供（不影响 zh 渲染）。
    struct Template {
        let zh: String
        let en: String?
    }

    // 模板表：templateId -> 各语言文案。键与 INSIGHT_TEMPLATES.md 小节标题一致。
    // 注意：表内绝不出现禁词表中的硬因果词（随测试扫描，命中即 fail）。
    static let all: [String: Template] = [
        // cooccurrence.sleep_anxiety（共现，最高合规风险）
        "cooccurrence.sleep_anxiety": Template(
            zh: "你的发作记录和睡眠较短的夜晚，常出现在相近的日子里（{nights} 次）。是否相关，可以和医生聊聊。",
            en: "Your episode notes and shorter-sleep nights have shown up around the same days ({nights} times). Whether they're related is worth talking over with your doctor."
        ),
        // baseline.calmer_week（基线偏离·更安静）
        "baseline.calmer_week": Template(
            zh: "这一周你记录的发作次数（{n} 次），比你近 30 天的平时要少一些。",
            en: "This week you logged fewer episodes ({n}) than your usual over the past 30 days."
        ),
        // baseline.busier_week（基线偏离·更吵）
        "baseline.busier_week": Template(
            zh: "这一周你记录的发作次数（{n} 次），比你近 30 天的平时要多一些。如果需要，可以和医生聊聊最近的状态。",
            en: "This week you logged more episodes ({n}) than your usual over the past 30 days. If it helps, you can share how you've been with your doctor."
        ),
        // descriptive.weekly_summary（描述性周览）
        "descriptive.weekly_summary": Template(
            zh: "本周：发作 {n} 次，平均每天睡眠约 {h} 小时，用药记录 {m} 次。这只是你记录的汇总。",
            en: "This week: {n} episodes, about {h} hours of sleep a day on average, {m} medication entries. Just a summary of what you logged."
        ),
        // descriptive.streak（连续记录里程碑·非评判）
        "descriptive.streak": Template(
            zh: "你已经连续记录 {days} 天了。记录这件事本身就不容易，谢谢你坚持照顾自己。",
            en: "You've logged {days} days in a row. Keeping a record isn't easy — thank you for looking after yourself."
        )
    ]

    // MARK: - 渲染契约（INSIGHT_TEMPLATES.md §渲染契约）
    // 按 card.templateId 取对应语言条目，用 card.params 做 {key} 字符串替换。
    // 找不到模板 → 返回 nil（展示层据此不显示该卡，绝不显示 raw templateId 或半渲染文本）。
    static func render(_ card: InsightCard, language: Language = .zh) -> String? {
        guard let template = all[card.templateId] else { return nil }
        guard let raw = text(of: template, language: language) else { return nil }
        return substitute(raw, params: card.params)
    }

    // 取指定语言文案；该语言缺失（如 en 未填）则返回 nil。
    private static func text(of template: Template, language: Language) -> String? {
        switch language {
        case .zh: return template.zh
        case .en: return template.en
        }
    }

    // 把 "{key}" 占位替换为 params 中的值；缺失的占位保持原样（不静默吞掉，方便发现漏填）。
    private static func substitute(_ raw: String, params: [String: String]) -> String {
        var result = raw
        for (key, value) in params {
            result = result.replacingOccurrences(of: "{\(key)}", with: value)
        }
        return result
    }
}
