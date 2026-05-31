import Foundation

// MARK: - AD4 导出管线：数据契约
// 报告生成重构为「选数据 → 脱敏 → 排版 → 渲染」插件化管线（契约 §3b C1）。
// 新增 section 只需实现 ReportSection 并加进 ReportLayout，不改主干。

// 睡眠统计摘要（睡眠与恢复 / 趋势 / 问诊清单共用），在 select 阶段一次算好。
struct SleepReportSummary: Equatable {
    var sessionCount: Int
    var averageDailyTotalHours: Double
    var averageDailyDaytimeHours: Double
    var daytimeSessionCount: Int
    var medicationSleepCount: Int
    var anxietyRecoveryCount: Int
    var averageSleepQuality: Double
    var averageWakeEnergy: Double
    var preSleepTop: [(String, Int)]
    var afterWakeTop: [(String, Int)]
    var afterWakeCounts: [String: Int]

    // 醒来仍困 + 头昏的合计次数，多处文案复用。
    var stillTiredCount: Int {
        afterWakeCounts["仍然困", default: 0] + afterWakeCounts["头昏", default: 0]
    }

    static func == (lhs: SleepReportSummary, rhs: SleepReportSummary) -> Bool {
        lhs.sessionCount == rhs.sessionCount &&
        lhs.averageDailyTotalHours == rhs.averageDailyTotalHours &&
        lhs.daytimeSessionCount == rhs.daytimeSessionCount &&
        lhs.medicationSleepCount == rhs.medicationSleepCount &&
        lhs.anxietyRecoveryCount == rhs.anxietyRecoveryCount
    }
}

// select 阶段产物：按时间范围过滤后的数据 + 预聚合统计。渲染阶段只读这里，不再重复过滤。
struct ReportData {
    let range: DateRange
    let now: Date
    let start: Date
    let calendar: Calendar

    let episodes: [AnxietyEpisode]
    let medications: [MedicationLog]
    let checkIns: [DailyCheckIn]
    let frictions: [StudyFrictionLog]
    let sleepSessions: [SleepSession]

    // 预聚合（与原 ReportGenerator 完全同口径）。
    let episodeCount: Int
    let maxIntensity: Int
    let averageIntensity: Double
    let topTriggers: [(String, Int)]
    let topSymptoms: [(String, Int)]
    let medicationCount: Int
    let averageSedation: Double
    let fatigueRelatedCount: Int
    let sleepStats: SleepReportSummary
    let averageSleep: Double
    let averageEnergy: Double
    let averageStartupDifficulty: Double
    let topFrictions: [(String, Int)]
    let minimumStepCompletionRatio: String
}

// 数据类型标识（与 ExportProfile.includedDataTypes / InsightDataType 对齐的字符串）。
enum ReportDataType: String, CaseIterable {
    case checkin
    case anxiety
    case medication
    case friction
    case sleep
}

// 渲染上下文：选好的数据 + 脱敏选项 + 受众 + 纳入的数据类型集合。
struct ReportRenderContext {
    let data: ReportData
    let redactionOptions: ExportRedactionOptions
    let audience: ExportAudience
    // 纳入的数据类型；空集合表示「全都要」（默认医生视角）。
    let includedTypes: Set<ReportDataType>

    // 某类数据是否纳入本次导出（空集合视为全纳入）。
    func includes(_ type: ReportDataType) -> Bool {
        includedTypes.isEmpty || includedTypes.contains(type)
    }
}

// 排版阶段的基本单元：一个 section 自带「是否出现」判断与渲染逻辑。
protocol ReportSection {
    // 标题（用于排版日志/调试），渲染输出里以 "## 标题" 形式出现。
    var heading: String { get }
    // 当前上下文下是否应渲染该 section（按受众/纳入数据类型裁剪）。
    func isIncluded(in context: ReportRenderContext) -> Bool
    // 渲染成 Markdown 行（不含末尾空行，拼装由管线负责）。
    func render(in context: ReportRenderContext) -> [String]
}

extension ReportSection {
    func isIncluded(in context: ReportRenderContext) -> Bool { true }
}
