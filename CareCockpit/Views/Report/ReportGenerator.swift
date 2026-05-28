import Foundation

struct ReportGenerator {
    static func generateMarkdown(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> String {
        let start = range.startDate(now: now, calendar: calendar)
        let end = now

        let scopedEpisodes = episodes.filter { $0.startTime >= start && $0.startTime <= end }
        let scopedMedications = medications.filter { $0.time >= start && $0.time <= end }
        let scopedCheckIns = checkIns.filter { $0.date >= start && $0.date <= end }
        let scopedFrictions = frictions.filter { $0.time >= start && $0.time <= end }

        let episodeCount = scopedEpisodes.count
        let maxIntensity = scopedEpisodes.map(\.intensity).max() ?? 0
        let averageIntensity = average(scopedEpisodes.map(\.intensity))
        let topTriggers = topThree(scopedEpisodes.flatMap(\.triggers))
        let topSymptoms = topThree(scopedEpisodes.flatMap(\.symptoms))

        let medicationCount = scopedMedications.count
        let averageSedation = average(scopedMedications.map(\.sedationLevel))
        let fatigueRelatedCount = scopedMedications.filter { log in
            let sideEffects = Set(log.sideEffects)
            return sideEffects.contains("困倦") || sideEffects.contains("乏力")
        }.count

        let averageSleep = average(scopedCheckIns.map(\.sleepHours))
        let averageEnergy = average(scopedCheckIns.map(\.energyScore))
        let averageStartupDifficulty = average(scopedCheckIns.map(\.startupDifficulty))
        let topFrictions = topThree(scopedFrictions.flatMap(\.frictionTypes))

        var lines: [String] = []
        lines.append("# Care Cockpit 复查摘要")
        lines.append("")
        lines.append("时间范围：\(range.title)（\(formatDate(start)) - \(formatDate(end))）")
        lines.append("")
        lines.append("这份摘要来自个人记录，用于帮助复查沟通。它不做诊断，也不提供用药调整建议。")
        lines.append("")
        lines.append("## 焦虑/惊恐发作")
        lines.append("- 发作记录次数：\(episodeCount) 次")
        lines.append("- 最高焦虑强度：\(maxIntensity)/10")
        lines.append("- 平均焦虑强度：\(formatNumber(averageIntensity))/10")
        lines.append("- 高频触发因素 Top 3：\(formatTop(topTriggers))")
        lines.append("- 高频症状 Top 3：\(formatTop(topSymptoms))")
        lines.append("")
        lines.append("## 用药记录")
        lines.append("- 用药记录次数：\(medicationCount) 次")
        lines.append("- 平均镇静程度：\(formatNumber(averageSedation))/10")
        lines.append("- 药后困倦/乏力相关记录次数：\(fatigueRelatedCount) 次")
        lines.append("- 说明：本 App 只记录用药情况，不提供加药、减药、停药建议。用药调整请咨询医生。")
        lines.append("")
        lines.append("## 睡眠、精力与启动困难")
        lines.append("- 平均睡眠时长：\(formatNumber(averageSleep)) 小时")
        lines.append("- 平均精力分：\(formatNumber(averageEnergy))/10")
        lines.append("- 启动困难平均分：\(formatNumber(averageStartupDifficulty))/10")
        lines.append("- 高频启动摩擦 Top 3：\(formatTop(topFrictions))")

        let notes = importantNotes(
            episodes: scopedEpisodes,
            medications: scopedMedications,
            checkIns: scopedCheckIns,
            frictions: scopedFrictions
        )
        if !notes.isEmpty {
            lines.append("")
            lines.append("## 备注摘录")
            lines.append(contentsOf: notes)
        }

        lines.append("")
        lines.append("以上内容来自个人记录，仅供复查沟通参考，不构成医学诊断或治疗建议。")
        return lines.joined(separator: "\n")
    }

    private static func average(_ values: [Int]) -> Double {
        guard !values.isEmpty else { return 0 }
        return Double(values.reduce(0, +)) / Double(values.count)
    }

    private static func average(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0 }
        return values.reduce(0, +) / Double(values.count)
    }

    private static func topThree(_ values: [String]) -> [(String, Int)] {
        let counts = values.reduce(into: [String: Int]()) { result, value in
            let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { return }
            result[trimmed, default: 0] += 1
        }

        return counts
            .sorted { lhs, rhs in
                if lhs.value == rhs.value {
                    return lhs.key < rhs.key
                }
                return lhs.value > rhs.value
            }
            .prefix(3)
            .map { ($0.key, $0.value) }
    }

    private static func formatTop(_ values: [(String, Int)]) -> String {
        guard !values.isEmpty else { return "暂无记录" }
        return values.map { "\($0.0)（\($0.1) 次）" }.joined(separator: "、")
    }

    private static func formatNumber(_ value: Double) -> String {
        String(format: "%.1f", value)
    }

    private static func formatDate(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateStyle = .medium
        formatter.timeStyle = .none
        return formatter.string(from: date)
    }

    private static func importantNotes(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog]
    ) -> [String] {
        var notes: [String] = []

        for episode in episodes where !episode.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            notes.append("- \(formatDate(episode.startTime)) 焦虑发作：\(episode.note)")
        }
        for medication in medications where !medication.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            notes.append("- \(formatDate(medication.time)) 用药：\(medication.note)")
        }
        for checkIn in checkIns where !checkIn.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            notes.append("- \(formatDate(checkIn.date)) 今日状态：\(checkIn.note)")
        }
        for friction in frictions where !friction.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            notes.append("- \(formatDate(friction.time)) 启动困难：\(friction.note)")
        }

        return Array(notes.prefix(8))
    }
}

