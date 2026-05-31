import Foundation

// C3 问诊清单条目：根据近期记录用「模板化」问题生成，用户可勾选带进复查。
// 设计要点（契约 §3b C3）：
//  - 内存生成即可，**不进备份、不进 SwiftData**（轻量、用完即弃，避免污染数据模型与备份兼容面）。
//  - 问题文案只来自模板（ReportDoctorQuestions），守 R5/R6：转介语言，绝不自由生成医疗结论。
//  - sourceReference 仅作来源说明（如「最近 7 天记录」），不引用具体记录主键，避免跨设备失效。
struct QuestionListItem: Identifiable, Equatable {
    let id: String          // 确定性：问题文案的稳定哈希友好键，便于勾选状态去重
    let text: String        // 模板化问题文案
    let sourceReference: String // 来源说明（哪段记录触发了这个问题）
    var isChecked: Bool

    init(id: String, text: String, sourceReference: String, isChecked: Bool = false) {
        self.id = id
        self.text = text
        self.sourceReference = sourceReference
        self.isChecked = isChecked
    }
}

// 按近期记录生成问诊清单（模板化）。复用 ReportDoctorQuestions 的转介语言，保证合规口径一致。
enum QuestionListGenerator {
    static func generate(for data: ReportData) -> [QuestionListItem] {
        let reference = "\(data.range.title)的记录"
        let rawQuestions = ReportDoctorQuestions.questions(for: data)

        // ReportDoctorQuestions 返回的是带「- 」前缀的 Markdown 列表项，这里清洗成纯文案。
        return rawQuestions.enumerated().map { index, raw in
            let text = raw
                .replacingOccurrences(of: "- 可以问问医生：", with: "")
                .replacingOccurrences(of: "- ", with: "")
                .trimmingCharacters(in: .whitespaces)
            return QuestionListItem(
                id: "q-\(index)-\(text.hashValue)",
                text: text,
                sourceReference: reference
            )
        }
    }

    // 把勾选的问题导出成一段可带进复查的 Markdown（接入 C1 报告或单独分享）。
    static func exportChecked(_ items: [QuestionListItem]) -> String {
        let checked = items.filter(\.isChecked)
        guard !checked.isEmpty else { return "" }
        var lines = ["## 我想问医生的问题"]
        lines.append(contentsOf: checked.map { "- \($0.text)" })
        lines.append("- 以上问题来自个人记录整理，供复查沟通参考。")
        return lines.joined(separator: "\n")
    }
}
