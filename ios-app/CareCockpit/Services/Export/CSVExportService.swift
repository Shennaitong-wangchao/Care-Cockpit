import Foundation

// MARK: - C6 CSV 导出（结构化记录导出，走 AD4 插件化导出管线的兄弟格式）
// 把五类记录各导成一段带表头的 CSV，拼进一个文本块（用分组标题分隔），便于 Excel/表格软件读取。
// 纯函数、可单测；不脱敏（脱敏档位由 Markdown/PDF 管线负责，CSV 面向「自己导出全量结构化数据」场景）。
// 红线：CSV 只搬运用户已记录的原始字段，不做任何解读/评价（R5/R6），表头与字段一一对应。
enum CSVExportService {
    // 单类记录的一段 CSV：分组标题（如 "# 焦虑发作"）+ 表头行 + 数据行。
    struct Section {
        let title: String
        let header: [String]
        let rows: [[String]]
    }

    // 导出全部五类记录为一个 CSV 文本（UTF-8，含 BOM 便于 Excel 正确识别中文）。
    static func export(
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession]
    ) -> String {
        let sections = [
            checkInSection(checkIns),
            episodeSection(episodes),
            medicationSection(medications),
            sleepSection(sleepSessions),
            frictionSection(frictions)
        ]
        // BOM + 各段之间空一行，方便阅读；空段也保留表头，导出结构稳定可预测。
        let body = sections.map(render).joined(separator: "\n\n")
        return "\u{FEFF}" + body + "\n"
    }

    // MARK: - 各类记录 → Section

    static func checkInSection(_ checkIns: [DailyCheckIn]) -> Section {
        Section(
            title: "每日打卡",
            header: ["id", "date", "moodScore", "anxietyScore", "energyScore",
                     "sleepHours", "sleepQuality", "bodyStatus", "startupDifficulty",
                     "note", "tags", "createdAt", "updatedAt"],
            rows: checkIns.map { c in
                [c.id.uuidString, iso(c.date), str(c.moodScore), str(c.anxietyScore),
                 str(c.energyScore), str(c.sleepHours), str(c.sleepQuality),
                 c.bodyStatus ?? "", str(c.startupDifficulty), c.note,
                 list(c.tags), iso(c.createdAt), iso(c.updatedAt)]
            }
        )
    }

    static func episodeSection(_ episodes: [AnxietyEpisode]) -> Section {
        Section(
            title: "焦虑发作",
            header: ["id", "startTime", "endTime", "intensity", "symptoms",
                     "triggers", "copingActions", "medicationTaken", "note", "tags",
                     "createdAt", "updatedAt"],
            rows: episodes.map { e in
                [e.id.uuidString, iso(e.startTime), iso(e.endTime), str(e.intensity),
                 list(e.symptoms), list(e.triggers), list(e.copingActions),
                 bool(e.medicationTaken), e.note, list(e.tags),
                 iso(e.createdAt), iso(e.updatedAt)]
            }
        )
    }

    static func medicationSection(_ medications: [MedicationLog]) -> Section {
        Section(
            title: "用药记录",
            header: ["id", "time", "medicineName", "doseText", "reason",
                     "effectOnsetMinutes", "sedationLevel", "sedationDurationHours",
                     "sideEffects", "note", "tags", "createdAt", "updatedAt"],
            rows: medications.map { m in
                [m.id.uuidString, iso(m.time), m.medicineName, m.doseText, m.reason,
                 str(m.effectOnsetMinutes), str(m.sedationLevel), str(m.sedationDurationHours),
                 list(m.sideEffects), m.note, list(m.tags), iso(m.createdAt), iso(m.updatedAt)]
            }
        )
    }

    static func sleepSection(_ sleepSessions: [SleepSession]) -> Section {
        Section(
            title: "睡眠记录",
            header: ["id", "startTime", "endTime", "durationMinutes", "sleepType",
                     "sleepQuality", "wakeEnergy", "wakeMood", "preSleepState",
                     "afterWakeState", "relatedMedication", "relatedAnxiety",
                     "relatedIllness", "note", "source", "createdAt", "updatedAt"],
            rows: sleepSessions.map { s in
                [s.id.uuidString, iso(s.startTime), iso(s.endTime),
                 str(s.effectiveDurationMinutes), s.sleepType, str(s.sleepQuality),
                 str(s.wakeEnergy), str(s.wakeMood), list(s.preSleepState),
                 list(s.afterWakeState), bool(s.relatedMedication), bool(s.relatedAnxiety),
                 bool(s.relatedIllness), s.note, s.source.rawValue,
                 iso(s.createdAt), iso(s.updatedAt)]
            }
        )
    }

    static func frictionSection(_ frictions: [StudyFrictionLog]) -> Section {
        Section(
            title: "学习启动",
            header: ["id", "time", "subject", "plannedTask", "frictionTypes",
                     "minimumNextStep", "completedMinimumStep", "note",
                     "createdAt", "updatedAt"],
            rows: frictions.map { f in
                [f.id.uuidString, iso(f.time), f.subject ?? "", f.plannedTask,
                 list(f.frictionTypes), f.minimumNextStep, bool(f.completedMinimumStep),
                 f.note, iso(f.createdAt), iso(f.updatedAt)]
            }
        )
    }

    // MARK: - 渲染与转义

    // 一段 Section → "# 标题" + CSV 表格。数据行用 RFC4180 转义。
    static func render(_ section: Section) -> String {
        var lines = ["# \(section.title)", csvLine(section.header)]
        lines.append(contentsOf: section.rows.map(csvLine))
        return lines.joined(separator: "\n")
    }

    // 一行字段 → 逗号分隔，每个字段按需加引号转义。
    private static func csvLine(_ fields: [String]) -> String {
        fields.map(escape).joined(separator: ",")
    }

    // RFC4180 转义：含逗号/引号/换行时整体加双引号，内部双引号翻倍。
    static func escape(_ field: String) -> String {
        let needsQuote = field.contains(",") || field.contains("\"")
            || field.contains("\n") || field.contains("\r")
        guard needsQuote else { return field }
        return "\"" + field.replacingOccurrences(of: "\"", with: "\"\"") + "\""
    }

    // MARK: - 字段格式化辅助

    private static let isoFormatter: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        return f
    }()

    private static func iso(_ date: Date?) -> String {
        guard let date else { return "" }
        return isoFormatter.string(from: date)
    }

    // 多值列表用分号连接（不用逗号，避开 CSV 分隔符歧义）。
    private static func list(_ values: [String]) -> String {
        values.joined(separator: ";")
    }

    private static func str(_ value: Int?) -> String { value.map(String.init) ?? "" }
    private static func str(_ value: Double?) -> String {
        guard let value else { return "" }
        // 整数值不带小数点，其余保留原值，避免 "7.0" 噪声。
        return value == value.rounded() ? String(Int(value)) : String(value)
    }
    private static func bool(_ value: Bool) -> String { value ? "true" : "false" }
}
