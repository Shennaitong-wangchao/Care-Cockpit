import Foundation

// MARK: - RenderedInsightCard
// 展示层用的「已渲染洞察卡」：把 InsightEngine 输出的 InsightCard 经 InsightTemplates 渲染成最终文案后的视图模型。
// 文案只来自模板表（R5/R6），引擎只填数值占位；本结构不持有任何自由文本。
// showsDoctorExit：共现 / 基线类卡片必须在 UI 上带「和医生聊聊」转介出口（R7）。
struct RenderedInsightCard: Identifiable, Equatable {
    let id: String              // 复用 InsightCard.id（templateId + 窗起始），双端一致、可去重
    let templateId: String
    let category: InsightCategory
    let text: String            // InsightTemplates 渲染后的最终展示文案
    let involvedTypes: [String]
    let showsDoctorExit: Bool   // 共现 + 基线卡带转介出口；描述类（周览/里程碑）不带

    // 给 VoiceOver / 测试用的分类中文标签（纯展示，不分级、不报警，守 R8）。
    var categoryLabel: String {
        switch category {
        case .cooccurrence: return "共现观察"
        case .baseline: return "和平时相比"
        case .descriptive: return "记录汇总"
        }
    }
}

// MARK: - InsightFeed
// 纯函数：把记录快照喂给 InsightEngine，再用 InsightTemplates 渲染成 [RenderedInsightCard]。
// 无 IO、无副作用，便于单测（输入确定 → 输出确定）。
// 服务 B2（共现）/ B3（周览）/ B5（基线偏离）/ B7（里程碑）——它们都消费同一份引擎输出，只是展示分区不同。
enum InsightFeed {
    // 渲染整组卡片。渲染失败（模板缺失）的卡直接丢弃——绝不显示 raw templateId 或半渲染文本。
    static func render(
        _ input: InsightInput,
        language: InsightTemplates.Language = .zh
    ) -> [RenderedInsightCard] {
        InsightEngine.generate(input).compactMap { card in
            guard let text = InsightTemplates.render(card, language: language) else { return nil }
            return RenderedInsightCard(
                id: card.id,
                templateId: card.templateId,
                category: card.category,
                text: text,
                involvedTypes: card.involvedTypes,
                showsDoctorExit: requiresDoctorExit(card.category)
            )
        }
    }

    // 便捷重载：直接传记录数组 + today + 时区，内部组 InsightInput。
    static func render(
        checkIns: [DailyCheckIn] = [],
        episodes: [AnxietyEpisode] = [],
        medications: [MedicationLog] = [],
        sleeps: [SleepSession] = [],
        frictions: [StudyFrictionLog] = [],
        today: LocalDate,
        zone: TimeZone,
        language: InsightTemplates.Language = .zh
    ) -> [RenderedInsightCard] {
        let input = InsightInput(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            sleeps: sleeps,
            frictions: frictions,
            today: today,
            zone: zone
        )
        return render(input, language: language)
    }

    // 按分类切片，供展示层把不同卡放进不同区块（B3 周览单独成段、B2/B5 卡片组等）。
    static func filter(
        _ cards: [RenderedInsightCard],
        category: InsightCategory
    ) -> [RenderedInsightCard] {
        cards.filter { $0.category == category }
    }

    // 转介出口规则：共现（最高合规风险）与基线偏离卡都要带「和医生聊聊」（R7）。
    // 描述类（weekly_summary / streak）是纯汇总与鼓励，不带转介出口。
    private static func requiresDoctorExit(_ category: InsightCategory) -> Bool {
        switch category {
        case .cooccurrence, .baseline:
            return true
        case .descriptive:
            return false
        }
    }
}

// MARK: - LocalDate 便捷构造（展示层从 Date 取「今天」）
extension LocalDate {
    // 用给定时区的公历，从某个 Date 取本地「今天」。展示层入口用 Date() + .current。
    static func today(now: Date = Date(), zone: TimeZone = .current) -> LocalDate {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        return LocalDate(date: now, calendar: calendar)
    }
}
