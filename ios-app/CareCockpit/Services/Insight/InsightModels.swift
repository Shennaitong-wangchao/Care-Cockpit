import Foundation

// MARK: - LocalDate
// 仅含年月日的「本地日」值类型（SPEC §2 的 LocalDate）。
// 用途：归日基准、时间窗端点、卡片 ID 的稳定组成部分。
// 不带时区/时分秒，保证两端对同一份输入产出逐字段一致的日期表示（R9）。
struct LocalDate: Hashable, Comparable, Codable {
    let year: Int
    let month: Int
    let day: Int

    init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    // 从 Date 在给定日历下取年月日。日历的时区由 InsightInput.zone 决定。
    init(date: Date, calendar: Calendar) {
        let c = calendar.dateComponents([.year, .month, .day], from: date)
        self.year = c.year ?? 1970
        self.month = c.month ?? 1
        self.day = c.day ?? 1
    }

    // 还原为当日 0 点的 Date（用于配合 Calendar 做日期算术）。
    func startOfDay(in calendar: Calendar) -> Date {
        var c = DateComponents()
        c.year = year
        c.month = month
        c.day = day
        return calendar.date(from: c) ?? Date(timeIntervalSince1970: 0)
    }

    // 偏移若干天，返回新的 LocalDate（正负皆可）。
    func adding(days: Int, calendar: Calendar) -> LocalDate {
        let base = startOfDay(in: calendar)
        let shifted = calendar.date(byAdding: .day, value: days, to: base) ?? base
        return LocalDate(date: shifted, calendar: calendar)
    }

    // ISO "yyyy-MM-dd"，零填充。卡片 ID 与跨端对拍都依赖这个稳定字符串。
    var isoString: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    static func < (lhs: LocalDate, rhs: LocalDate) -> Bool {
        if lhs.year != rhs.year { return lhs.year < rhs.year }
        if lhs.month != rhs.month { return lhs.month < rhs.month }
        return lhs.day < rhs.day
    }
}

// MARK: - 分类与级别
// 卡片大类。排序优先级 cooccurrence > baseline > descriptive（SPEC §5）。
enum InsightCategory: String, Codable, CaseIterable {
    case cooccurrence
    case baseline
    case descriptive

    // 排序权重：数值越小越靠前。
    var sortPriority: Int {
        switch self {
        case .cooccurrence: return 0
        case .baseline: return 1
        case .descriptive: return 2
        }
    }
}

// 卡片级别永远是 info：不分级、不报警（守 R8，评分不驱动行为）。
enum InsightSeverity: String, Codable {
    case info
}

// 参与的数据类型。rawValue 即 SPEC §3 约定的字符串，双端一致。
// canonicalOrder 决定 involvedTypes 数组的稳定顺序（R9）。
enum InsightDataType: String, Codable, CaseIterable {
    case sleep
    case anxiety
    case medication
    case checkin
    case friction

    // SPEC §3 列举顺序：sleep/anxiety/medication/checkin/friction。
    var canonicalOrder: Int {
        switch self {
        case .sleep: return 0
        case .anxiety: return 1
        case .medication: return 2
        case .checkin: return 3
        case .friction: return 4
        }
    }

    // 把一组类型整理成稳定有序的字符串数组（去重 + 按 canonicalOrder）。
    static func sortedRawValues(_ types: Set<InsightDataType>) -> [String] {
        types.sorted { $0.canonicalOrder < $1.canonicalOrder }.map(\.rawValue)
    }
}

// MARK: - 输入契约（SPEC §2）
// 记录快照 + 显式 today + 时区。引擎据此做归日与时间窗计算。
// 注意：这里持有的是领域模型实例（SwiftData @Model），引擎只读不写，
// 不做任何 IO/平台调用，符合 AD2「洞察引擎纯函数化」。
struct InsightInput {
    let checkIns: [DailyCheckIn]
    let episodes: [AnxietyEpisode]
    let medications: [MedicationLog]
    let sleeps: [SleepSession]
    let frictions: [StudyFrictionLog]
    let today: LocalDate
    let zone: TimeZone

    init(
        checkIns: [DailyCheckIn] = [],
        episodes: [AnxietyEpisode] = [],
        medications: [MedicationLog] = [],
        sleeps: [SleepSession] = [],
        frictions: [StudyFrictionLog] = [],
        today: LocalDate,
        zone: TimeZone
    ) {
        self.checkIns = checkIns
        self.episodes = episodes
        self.medications = medications
        self.sleeps = sleeps
        self.frictions = frictions
        self.today = today
        self.zone = zone
    }
}

// MARK: - 输出契约（SPEC §3）
// 卡片不含最终文案——文案在展示层用 templateId + params 查 InsightTemplates 渲染，
// 保证文案改动只动模板表（R5/R6）。
struct InsightCard: Equatable, Hashable {
    let id: String              // 确定性：templateId + 主时间窗起始日，双端同 ID、可去重
    let templateId: String      // 对应 INSIGHT_TEMPLATES.md 的模板键
    let category: InsightCategory
    let windowStart: LocalDate
    let windowEnd: LocalDate
    let involvedTypes: [String]  // 参与的数据类型，按 canonicalOrder 稳定排序
    let params: [String: String] // 模板占位填充值（已格式化的字符串）
    let severity: InsightSeverity // 永远 info（守 R8）

    init(
        templateId: String,
        category: InsightCategory,
        windowStart: LocalDate,
        windowEnd: LocalDate,
        involvedTypes: [String],
        params: [String: String],
        severity: InsightSeverity = .info
    ) {
        // ID 约定：templateId + "#" + windowStart.isoString。双端必须用同一格式（R9）。
        self.id = "\(templateId)#\(windowStart.isoString)"
        self.templateId = templateId
        self.category = category
        self.windowStart = windowStart
        self.windowEnd = windowEnd
        self.involvedTypes = involvedTypes
        self.params = params
        self.severity = severity
    }
}
