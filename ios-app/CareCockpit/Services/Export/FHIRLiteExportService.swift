import Foundation

// MARK: - C6 FHIR-lite 导出（基础 Observation 资源映射，标注「非正式医疗数据交换」）
// 把可量化的记录映射成 FHIR R4 风格的 Observation 资源，打包成一个 Bundle(type=collection)。
// 明确边界：这是「轻量」映射，仅供个人导出/技术对接试验，不构成正式临床数据交换、不附带诊断语义（R5/R6）。
// 范围：把 DailyCheckIn 的几个 0-10 自评分、SleepSession 的睡眠时长映射为 Observation。
//   发作/用药这类带主观叙述与潜在解读风险的记录不在此 FHIR 映射内，避免被误读为临床结论。
// 纯函数、可单测，输出标准 JSON 字符串。
enum FHIRLiteExportService {
    // 资源唯一性靠记录自身 UUID + 指标后缀拼成，保证多次导出稳定可对账。
    static func export(
        checkIns: [DailyCheckIn],
        sleepSessions: [SleepSession]
    ) -> String {
        var entries: [[String: Any]] = []

        for c in checkIns {
            // 每个自评分映射为一个 Observation，code 用自定义 system + 本地码（非 LOINC，避免冒充正式编码）。
            entries.append(observationEntry(
                id: "\(c.id.uuidString)-mood", recordedDate: c.date,
                code: "mood-score", display: "Self-rated mood (0-10)",
                value: Double(c.moodScore), unit: "score"))
            entries.append(observationEntry(
                id: "\(c.id.uuidString)-anxiety", recordedDate: c.date,
                code: "anxiety-score", display: "Self-rated anxiety (0-10)",
                value: Double(c.anxietyScore), unit: "score"))
            entries.append(observationEntry(
                id: "\(c.id.uuidString)-energy", recordedDate: c.date,
                code: "energy-score", display: "Self-rated energy (0-10)",
                value: Double(c.energyScore), unit: "score"))
        }

        for s in sleepSessions {
            guard let minutes = s.effectiveDurationMinutes else { continue }
            entries.append(observationEntry(
                id: "\(s.id.uuidString)-sleep", recordedDate: s.startTime,
                code: "sleep-duration", display: "Sleep duration",
                value: Double(minutes) / 60.0, unit: "h"))
        }

        let bundle: [String: Any] = [
            "resourceType": "Bundle",
            "type": "collection",
            // 标注非正式交换；放在 meta.tag，遵循 FHIR 结构又不污染数据语义。
            "meta": [
                "tag": [[
                    "system": "https://carecockpit.app/fhir/tags",
                    "code": "informal-export",
                    "display": "Informal personal export — not for formal clinical data exchange"
                ]]
            ],
            "entry": entries
        ]

        return jsonString(bundle)
    }

    // 构造一个 Observation entry（FHIR Bundle.entry 包一层 resource）。
    private static func observationEntry(
        id: String, recordedDate: Date, code: String, display: String,
        value: Double, unit: String
    ) -> [String: Any] {
        let observation: [String: Any] = [
            "resourceType": "Observation",
            "id": id,
            "status": "final",
            "code": [
                "coding": [[
                    "system": "https://carecockpit.app/fhir/codes",
                    "code": code,
                    "display": display
                ]]
            ],
            "effectiveDateTime": iso(recordedDate),
            "valueQuantity": [
                "value": roundedValue(value),
                "unit": unit,
                "system": "https://carecockpit.app/fhir/units",
                "code": unit
            ]
        ]
        return ["resource": observation]
    }

    // MARK: - 辅助

    private static let isoFormatter: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        return f
    }()

    private static func iso(_ date: Date) -> String {
        isoFormatter.string(from: date)
    }

    // 保留两位小数，去掉浮点噪声（如 7.5 而非 7.500000001）。
    private static func roundedValue(_ value: Double) -> Double {
        (value * 100).rounded() / 100
    }

    // 稳定排序键 + 漂亮打印，便于人读与测试对账。
    private static func jsonString(_ object: [String: Any]) -> String {
        guard
            let data = try? JSONSerialization.data(
                withJSONObject: object,
                options: [.prettyPrinted, .sortedKeys]
            ),
            let string = String(data: data, encoding: .utf8)
        else {
            return "{}"
        }
        return string
    }
}
