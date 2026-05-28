import Foundation

struct WeeklyReviewSummary {
    var markdown: String
    var recordDays: Int
    var topTriggers: [(String, Int)]
    var topCopingActions: [(String, Int)]
    var topFrictionTypes: [(String, Int)]
}

enum WeeklyReviewGenerator {
    static func generateMarkdown(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> String {
        generate(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            now: now,
            calendar: calendar
        ).markdown
    }

    static func generate(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> WeeklyReviewSummary {
        let start = DateRange.last7.startDate(now: now, calendar: calendar)
        let scopedEpisodes = episodes.filter { $0.startTime >= start && $0.startTime <= now }
        let scopedMedications = medications.filter { $0.time >= start && $0.time <= now }
        let scopedCheckIns = checkIns.filter { $0.date >= start && $0.date <= now }
        let scopedFrictions = frictions.filter { $0.time >= start && $0.time <= now }

        let recordDays = Set(
            scopedEpisodes.map { calendar.startOfDay(for: $0.startTime) }
            + scopedMedications.map { calendar.startOfDay(for: $0.time) }
            + scopedCheckIns.map { calendar.startOfDay(for: $0.date) }
            + scopedFrictions.map { calendar.startOfDay(for: $0.time) }
        ).count

        let topTriggers = ReportGenerator.topItems(scopedEpisodes.flatMap(\.triggers), limit: 3)
        let topCopingActions = ReportGenerator.topItems(scopedEpisodes.flatMap(\.copingActions), limit: 3)
        let topFrictionTypes = ReportGenerator.topItems(scopedFrictions.flatMap(\.frictionTypes), limit: 3)
        let maxEpisode = scopedEpisodes.max { $0.intensity < $1.intensity }
        let lowestEnergy = scopedCheckIns.min { $0.energyScore < $1.energyScore }
        let averageSleep = average(scopedCheckIns.map(\.sleepHours))
        let averageStartupDifficulty = average(scopedCheckIns.map(\.startupDifficulty))

        var lines: [String] = []
        lines.append("# Care Cockpit 周回顾")
        lines.append("")
        lines.append("这一页只用于自我观察和复查整理，不评价表现好坏，也不提供医疗或用药建议。")
        lines.append("")
        lines.append("## 本周概览")
        lines.append("- 本周记录天数：\(recordDays) 天")
        lines.append("- 焦虑高峰：\(anxietyPeakText(maxEpisode))")
        lines.append("- 精力低谷：\(energyLowText(lowestEnergy))")
        lines.append("- 睡眠概况：\(sleepText(averageSleep, count: scopedCheckIns.count))")
        lines.append("- 启动困难概况：\(startupText(averageStartupDifficulty, frictions: scopedFrictions.count))")
        lines.append("- 最常见触发因素：\(formatTop(topTriggers))")
        lines.append("- 较常记录的应对方式：\(formatTop(topCopingActions))")
        lines.append("")
        lines.append("## 温和观察")
        lines.append(observationText(topFrictionTypes: topFrictionTypes, topTriggers: topTriggers))
        lines.append("")
        lines.append("## 下周可以继续观察的 3 个问题")
        lines.append("- 当任务被拆小后，启动难度是否有变化？")
        lines.append("- 哪些时间段更适合安排低压力任务？")
        lines.append("- 哪些求助或安抚方式对自己更稳定？")
        lines.append("")
        lines.append("如出现明显不适或安全风险，请联系家人、医生或急救。")

        return WeeklyReviewSummary(
            markdown: lines.joined(separator: "\n"),
            recordDays: recordDays,
            topTriggers: topTriggers,
            topCopingActions: topCopingActions,
            topFrictionTypes: topFrictionTypes
        )
    }

    private static func average(_ values: [Int]) -> Double {
        guard !values.isEmpty else { return 0 }
        return Double(values.reduce(0, +)) / Double(values.count)
    }

    private static func average(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0 }
        return values.reduce(0, +) / Double(values.count)
    }

    private static func anxietyPeakText(_ episode: AnxietyEpisode?) -> String {
        guard let episode else { return "暂无焦虑/惊恐发作记录" }
        return "\(formatDate(episode.startTime)) 强度 \(episode.intensity)/10"
    }

    private static func energyLowText(_ checkIn: DailyCheckIn?) -> String {
        guard let checkIn else { return "暂无今日状态记录" }
        return "\(formatDate(checkIn.date)) 精力 \(checkIn.energyScore)/10"
    }

    private static func sleepText(_ averageSleep: Double, count: Int) -> String {
        guard count > 0 else { return "暂无睡眠记录" }
        return "已记录 \(count) 天，平均 \(formatNumber(averageSleep)) 小时"
    }

    private static func startupText(_ averageStartupDifficulty: Double, frictions: Int) -> String {
        guard frictions > 0 || averageStartupDifficulty > 0 else { return "暂无启动困难记录" }
        return "启动困难平均 \(formatNumber(averageStartupDifficulty))/10，另有启动摩擦记录 \(frictions) 条"
    }

    private static func observationText(topFrictionTypes: [(String, Int)], topTriggers: [(String, Int)]) -> String {
        let friction = formatTop(topFrictionTypes)
        let triggers = formatTop(topTriggers)
        return "这一周的记录显示，启动困难较常与 \(friction) 一起出现；焦虑触发记录中较常见的是 \(triggers)。下周可以继续观察：当任务被拆小后，启动难度是否下降。"
    }

    private static func formatTop(_ values: [(String, Int)]) -> String {
        guard !values.isEmpty else { return "暂无记录" }
        return values.map { "\($0.0)（\($0.1) 次）" }.joined(separator: "、")
    }

    private static func formatDate(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateStyle = .short
        formatter.timeStyle = .none
        return formatter.string(from: date)
    }

    private static func formatNumber(_ value: Double) -> String {
        String(format: "%.1f", value)
    }
}
