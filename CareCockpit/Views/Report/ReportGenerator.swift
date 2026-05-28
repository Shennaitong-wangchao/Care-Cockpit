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
        let recentEpisodeSummaries = recentEpisodes(scopedEpisodes)
        let recentMedicationSummaries = recentMedications(scopedMedications)
        let recentFrictionSummaries = recentFrictions(scopedFrictions)
        let statusChanges = statusChangeSummary(
            episodes: scopedEpisodes,
            medications: scopedMedications,
            checkIns: scopedCheckIns,
            frictions: scopedFrictions,
            fatigueRelatedCount: fatigueRelatedCount
        )
        let doctorQuestions = doctorQuestionTemplates(
            episodeCount: episodeCount,
            medicationCount: medicationCount,
            fatigueRelatedCount: fatigueRelatedCount,
            topTriggers: topTriggers,
            topFrictions: topFrictions
        )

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
        lines.append("")
        lines.append("## 近期状态变化")
        lines.append(contentsOf: statusChanges)
        lines.append("")
        lines.append("## 复查时可向医生反馈的问题")
        lines.append(contentsOf: doctorQuestions)
        lines.append("")
        lines.append("## 原始记录摘要")
        lines.append("### 最近 3 条焦虑发作")
        lines.append(contentsOf: recentEpisodeSummaries)
        lines.append("")
        lines.append("### 最近 3 条用药记录")
        lines.append(contentsOf: recentMedicationSummaries)
        lines.append("")
        lines.append("### 最近 3 条启动困难记录")
        lines.append(contentsOf: recentFrictionSummaries)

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
        lines.append("以上内容来自个人记录，仅供复查沟通参考，不构成医学诊断或治疗建议。用药调整请咨询医生。")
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

    static func topThree(_ values: [String]) -> [(String, Int)] {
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

    private static func statusChangeSummary(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        fatigueRelatedCount: Int
    ) -> [String] {
        var lines: [String] = []

        let highIntensityEpisodes = episodes.filter { $0.intensity >= 7 }
        if highIntensityEpisodes.isEmpty {
            lines.append("- 最近记录中，暂未出现 7 分及以上的焦虑强度记录。")
        } else {
            let periods = topThree(highIntensityEpisodes.map { periodLabel(for: $0.startTime) })
            lines.append("- 最近记录中，焦虑强度 7 分及以上共 \(highIntensityEpisodes.count) 次，较常出现时段：\(formatTop(periods))。")
        }

        let triggerSummary = formatTop(topThree(episodes.flatMap(\.triggers)))
        lines.append("- 触发因素记录较多的是：\(triggerSummary)。")

        let frictionSummary = formatTop(topThree(frictions.flatMap(\.frictionTypes)))
        lines.append("- 启动困难主要与这些记录标签有关：\(frictionSummary)。")
        lines.append("- 药后困倦/乏力相关记录出现 \(fatigueRelatedCount) 次。")

        if !checkIns.isEmpty {
            lines.append("- 已记录 \(checkIns.count) 条睡眠与精力状态，可用于和医生讨论近期生活节律。")
        }

        if medications.isEmpty {
            lines.append("- 当前时间范围内没有用药记录。")
        }

        return lines
    }

    private static func doctorQuestionTemplates(
        episodeCount: Int,
        medicationCount: Int,
        fatigueRelatedCount: Int,
        topTriggers: [(String, Int)],
        topFrictions: [(String, Int)]
    ) -> [String] {
        var questions: [String] = []

        if medicationCount > 0 {
            questions.append("- 可向医生确认：当前按医嘱用药后的困倦、乏力或注意力变化，是否需要继续重点记录？")
        }

        if fatigueRelatedCount > 0 {
            questions.append("- 可向医生反馈：药后困倦/乏力出现 \(fatigueRelatedCount) 次，是否影响白天学习与生活？")
        }

        if episodeCount > 0 {
            questions.append("- 可向医生确认：近期焦虑/惊恐发作的频率、强度和触发因素，是否需要在复查时进一步评估？")
        }

        if let topTrigger = topTriggers.first {
            questions.append("- 可向医生反馈：记录里较常见的触发因素是「\(topTrigger.0)」，是否需要补充更细的场景记录？")
        }

        if let topFriction = topFrictions.first {
            questions.append("- 可向医生确认：启动困难中较常见的「\(topFriction.0)」是否和睡眠、精力或药后状态有关？")
        }

        questions.append("- 可向医生确认：下一阶段复查前，哪些记录指标最值得继续保留？")

        return Array(questions.prefix(6))
    }

    private static func recentEpisodes(_ episodes: [AnxietyEpisode]) -> [String] {
        let lines = episodes
            .sorted { $0.startTime > $1.startTime }
            .prefix(3)
            .map { episode in
                let triggerText = episode.triggers.prefix(2).joined(separator: "、")
                let symptomText = episode.symptoms.prefix(2).joined(separator: "、")
                return "- \(formatDateTime(episode.startTime))：强度 \(episode.intensity)/10，触发：\(triggerText.emptyFallback)，症状：\(symptomText.emptyFallback)"
            }
        return lines.isEmpty ? ["- 暂无记录"] : lines
    }

    private static func recentMedications(_ medications: [MedicationLog]) -> [String] {
        let lines = medications
            .sorted { $0.time > $1.time }
            .prefix(3)
            .map { log in
                let sideEffectText = log.sideEffects.prefix(2).joined(separator: "、")
                return "- \(formatDateTime(log.time))：\(log.medicineName) \(log.doseText)，原因：\(log.reason)，副作用：\(sideEffectText.emptyFallback)"
            }
        return lines.isEmpty ? ["- 暂无记录"] : lines
    }

    private static func recentFrictions(_ frictions: [StudyFrictionLog]) -> [String] {
        let lines = frictions
            .sorted { $0.time > $1.time }
            .prefix(3)
            .map { log in
                let frictionText = log.frictionTypes.prefix(2).joined(separator: "、")
                return "- \(formatDateTime(log.time))：\(log.subject ?? "未填科目")，最小步：\(log.minimumNextStep)，摩擦：\(frictionText.emptyFallback)"
            }
        return lines.isEmpty ? ["- 暂无记录"] : lines
    }

    private static func periodLabel(for date: Date, calendar: Calendar = .current) -> String {
        let hour = calendar.component(.hour, from: date)
        switch hour {
        case 5..<12:
            return "上午"
        case 12..<18:
            return "下午"
        case 18..<23:
            return "晚上"
        default:
            return "深夜/凌晨"
        }
    }

    private static func formatDateTime(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.dateStyle = .short
        formatter.timeStyle = .short
        return formatter.string(from: date)
    }
}

private extension String {
    var emptyFallback: String {
        isEmpty ? "未记录" : self
    }
}
