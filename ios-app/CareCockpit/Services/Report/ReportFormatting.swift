import Foundation

// 复查包渲染的纯格式化工具集（AD4 管线的「渲染」阶段共享件）。
// 从原 ReportGenerator 抽出，供 ReportGenerator 门面与各 ReportSection 复用，保证文案口径一致。
// 全部为无副作用纯函数，便于单测；不引入任何平台依赖。
enum ReportFormatting {

    // 取出现频次最高的若干项，按「频次降序、同频按 key 升序」稳定排序（与原实现逐字段一致）。
    static func topItems(_ values: [String], limit: Int) -> [(String, Int)] {
        let counts = countItems(values)
        return counts
            .sorted { lhs, rhs in
                if lhs.value == rhs.value {
                    return lhs.key < rhs.key
                }
                return lhs.value > rhs.value
            }
            .prefix(limit)
            .map { ($0.key, $0.value) }
    }

    static func topThree(_ values: [String]) -> [(String, Int)] {
        topItems(values, limit: 3)
    }

    // 统计每个非空 trim 后字符串的出现次数。
    static func countItems(_ values: [String]) -> [String: Int] {
        values.reduce(into: [String: Int]()) { result, value in
            let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { return }
            result[trimmed, default: 0] += 1
        }
    }

    static func average(_ values: [Int]) -> Double {
        guard !values.isEmpty else { return 0 }
        return Double(values.reduce(0, +)) / Double(values.count)
    }

    static func average(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0 }
        return values.reduce(0, +) / Double(values.count)
    }

    static func formatTop(_ values: [(String, Int)]) -> String {
        guard !values.isEmpty else { return "暂无记录" }
        return values.map { "\($0.0)（\($0.1) 次）" }.joined(separator: "、")
    }

    static func formatList(_ values: [String]) -> String {
        let cleaned = values.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
        return cleaned.isEmpty ? "未记录" : cleaned.joined(separator: "、")
    }

    static func formatNumber(_ value: Double) -> String {
        String(format: "%.1f", value)
    }

    // 时段标签：上午 / 下午 / 晚上 / 深夜（凌晨）。仅做描述性归类，不含任何医学判断。
    static func periodLabel(for date: Date, calendar: Calendar = .current) -> String {
        let hour = calendar.component(.hour, from: date)
        switch hour {
        case 5..<12: return "上午"
        case 12..<18: return "下午"
        case 18..<23: return "晚上"
        default: return "深夜/凌晨"
        }
    }

    // MARK: - 日期格式化（locale 固定 zh_CN，保证文案稳定、可测）

    private static let dateFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateStyle = .medium
        formatter.timeStyle = .none
        return formatter
    }()

    private static let dateTimeFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateStyle = .short
        formatter.timeStyle = .short
        return formatter
    }()

    private static let dateOnlyFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateStyle = .short
        formatter.timeStyle = .none
        return formatter
    }()

    static func formatDate(_ date: Date) -> String {
        dateFormatter.string(from: date)
    }

    // 脱敏开关 hidesExactTime 命中时只输出日期，隐藏具体时刻。
    static func formatDateTime(_ date: Date, redactionOptions: ExportRedactionOptions) -> String {
        let formatter = redactionOptions.hidesExactTime ? dateOnlyFormatter : dateTimeFormatter
        return formatter.string(from: date)
    }
}

// 表格/备注单元格的兜底清洗：空值占位「未记录」，并转义会破坏 Markdown 表格的竖线与换行。
extension String {
    var markdownCellFallback: String {
        let trimmed = trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? "未记录" : trimmed
            .replacingOccurrences(of: "|", with: "/")
            .replacingOccurrences(of: "\n", with: " ")
    }

    var shortFallback: String {
        let value = markdownCellFallback
        guard value.count > 40 else { return value }
        return "\(value.prefix(40))..."
    }
}
