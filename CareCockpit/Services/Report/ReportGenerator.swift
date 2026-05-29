import Foundation

struct ReportGenerator {
    static func generateMarkdown(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession] = [],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current,
        redactionOptions: ExportRedactionOptions = .none
    ) -> String {
        generateDoctorVisitPacketMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: range,
            now: now,
            calendar: calendar,
            redactionOptions: redactionOptions
        )
    }

    static func generateDoctorVisitPacketMarkdown(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession] = [],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current,
        redactionOptions: ExportRedactionOptions = .none
    ) -> String {
        let start = range.startDate(now: now, calendar: calendar)
        let scopedEpisodes = episodes.filter { $0.startTime >= start && $0.startTime <= now }
        let scopedMedications = medications.filter { $0.time >= start && $0.time <= now }
        let scopedCheckIns = checkIns.filter { $0.date >= start && $0.date <= now }
        let scopedFrictions = frictions.filter { $0.time >= start && $0.time <= now }
        let scopedSleepSessions = SleepSessionAggregator.sessions(in: range, from: sleepSessions, now: now, calendar: calendar)

        let episodeCount = scopedEpisodes.count
        let maxIntensity = scopedEpisodes.map(\.intensity).max() ?? 0
        let averageIntensity = average(scopedEpisodes.map(\.intensity))
        let topTriggers = topItems(scopedEpisodes.flatMap(\.triggers), limit: 5)
        let topSymptoms = topItems(scopedEpisodes.flatMap(\.symptoms), limit: 5)

        let medicationCount = scopedMedications.count
        let averageSedation = average(scopedMedications.map(\.sedationLevel))
        let fatigueRelatedCount = scopedMedications.filter { log in
            let sideEffects = Set(log.sideEffects)
            return sideEffects.contains("困倦") || sideEffects.contains("乏力")
        }.count

        let sleepStats = sleepSummary(sleepSessions: scopedSleepSessions, checkIns: scopedCheckIns, rangeDays: range.days)
        let averageSleep = sleepStats.averageDailyTotalHours
        let averageEnergy = average(scopedCheckIns.map(\.energyScore))
        let averageStartupDifficulty = average(scopedCheckIns.map(\.startupDifficulty))
        let topFrictions = topItems(scopedFrictions.flatMap(\.frictionTypes), limit: 5)
        let minimumStepCompletionRatio = completionRatio(scopedFrictions)

        var lines: [String] = []
        lines.append("# Care Cockpit 复查包")
        lines.append("")
        lines.append("## 数据范围")
        lines.append("- 时间范围：\(range.title)（\(formatDate(start)) - \(formatDate(now))）")
        lines.append("- 生成时间：\(formatDateTime(now, redactionOptions: redactionOptions))")
        lines.append("- 数据来源记录数量：今日状态 \(scopedCheckIns.count) 条，焦虑/惊恐发作 \(episodeCount) 条，用药 \(medicationCount) 条，学习启动摩擦 \(scopedFrictions.count) 条，睡眠记录 \(scopedSleepSessions.count) 条")
        lines.append("- 安全声明：\(AppConstants.medicalBoundaryNotice)")
        lines.append("- 隐私声明：\(AppConstants.privacyNote)")
        lines.append("- 脱敏状态：\(redactionOptions.isRedacted ? "已按用户选择隐藏部分敏感字段" : "未脱敏")")
        lines.append("")
        lines.append("## 状态概览")
        lines.append("- 焦虑发作次数：\(episodeCount) 次")
        lines.append("- 最高焦虑强度：\(maxIntensity)/10")
        lines.append("- 平均焦虑强度：\(formatNumber(averageIntensity))/10")
        lines.append("- 用药次数：\(medicationCount) 次")
        lines.append("- 平均镇静程度：\(formatNumber(averageSedation))/10")
        lines.append("- 药后困倦/乏力记录次数：\(fatigueRelatedCount) 次")
        lines.append("- 平均睡眠时长：\(formatNumber(averageSleep)) 小时")
        lines.append("- 平均精力分：\(formatNumber(averageEnergy))/10")
        lines.append("- 启动困难平均分：\(formatNumber(averageStartupDifficulty))/10")
        lines.append("- 高频触发因素 Top 5：\(formatTop(topTriggers))")
        lines.append("- 高频症状 Top 5：\(formatTop(topSymptoms))")
        lines.append("- 高频启动摩擦 Top 5：\(formatTop(topFrictions))")
        lines.append("")
        lines.append("## 睡眠与恢复")
        lines.append(contentsOf: sleepRecoverySection(stats: sleepStats, redactionOptions: redactionOptions))
        lines.append("")
        lines.append("## 趋势摘要")
        lines.append(contentsOf: trendSummary(
            episodes: scopedEpisodes,
            medications: scopedMedications,
            checkIns: scopedCheckIns,
            frictions: scopedFrictions,
            fatigueRelatedCount: fatigueRelatedCount,
            topTriggers: topTriggers,
            topFrictions: topFrictions,
            sleepStats: sleepStats,
            calendar: calendar
        ))
        lines.append("")
        lines.append("## 用药沟通表")
        lines.append("以下为个人记录，不代表用药建议。用药方案请以医生判断为准。")
        lines.append("")
        lines.append("| 时间 | 药名 | 剂量文本 | 原因 | 镇静程度 | 镇静持续时间 | 副作用 | 备注 |")
        lines.append("| --- | --- | --- | --- | --- | --- | --- | --- |")
        lines.append(contentsOf: medicationRows(scopedMedications, redactionOptions: redactionOptions))
        lines.append("")
        lines.append("## 焦虑发作时间线")
        lines.append(contentsOf: episodeTimeline(scopedEpisodes, redactionOptions: redactionOptions))
        lines.append("")
        lines.append("## 学习启动摩擦摘要")
        lines.append("- 高频摩擦类型：\(formatTop(topFrictions))")
        lines.append("- 常见最小动作：\(formatTop(topItems(scopedFrictions.map(\.minimumNextStep), limit: 5)))")
        lines.append("- 最小动作完成比例：\(minimumStepCompletionRatio)")
        lines.append("- 启动困难是状态信号，不是人格评价。")
        lines.append("")
        lines.append("### 最近记录摘要")
        lines.append(contentsOf: recentFrictionSummaries(scopedFrictions, redactionOptions: redactionOptions))
        lines.append("")
        lines.append("## 复查问题清单")
        lines.append(contentsOf: doctorQuestions(
            episodeCount: episodeCount,
            medicationCount: medicationCount,
            fatigueRelatedCount: fatigueRelatedCount,
            topTriggers: topTriggers,
            topFrictions: topFrictions,
            sleepStats: sleepStats
        ))
        lines.append("")
        lines.append("## 安全声明")
        lines.append("- \(AppConstants.medicalBoundaryNotice)")
        lines.append("- \(AppConstants.urgentHelpNotice)")
        lines.append("- 以上内容来自个人记录，仅供复查沟通参考。")

        return lines.joined(separator: "\n")
    }

    static func topThree(_ values: [String]) -> [(String, Int)] {
        topItems(values, limit: 3)
    }

    static func topItems(_ values: [String], limit: Int) -> [(String, Int)] {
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
            .prefix(limit)
            .map { ($0.key, $0.value) }
    }

    private static func trendSummary(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        fatigueRelatedCount: Int,
        topTriggers: [(String, Int)],
        topFrictions: [(String, Int)],
        sleepStats: SleepReportSummary,
        calendar: Calendar
    ) -> [String] {
        var lines: [String] = []

        let highIntensityEpisodes = episodes.filter { $0.intensity >= 7 }
        if highIntensityEpisodes.isEmpty {
            lines.append("- 记录显示，本时间范围内暂未出现 7 分及以上的焦虑强度记录。")
        } else {
            let periods = topItems(highIntensityEpisodes.map { periodLabel(for: $0.startTime, calendar: calendar) }, limit: 3)
            lines.append("- 记录显示，较高焦虑强度主要出现在：\(formatTop(periods))。")
        }

        lines.append("- 记录中较常见的触发因素包括：\(formatTop(topTriggers))。")
        lines.append("- 启动困难记录中较常见的因素包括：\(formatTop(topFrictions))。")
        lines.append("- 用药后困倦/乏力相关记录出现 \(fatigueRelatedCount) 次。")

        if !checkIns.isEmpty {
            lines.append("- 已记录 \(checkIns.count) 条睡眠与精力状态，可作为复查沟通材料。")
        }

        if sleepStats.sessionCount > 0 {
            lines.append("- 记录显示，睡眠片段共 \(sleepStats.sessionCount) 条，白天睡眠 \(sleepStats.daytimeSessionCount) 次。")
            if sleepStats.medicationSleepCount > 0 {
                lines.append("- 药后睡眠记录出现 \(sleepStats.medicationSleepCount) 次。")
            }
            if sleepStats.anxietyRecoveryCount > 0 {
                lines.append("- 焦虑后恢复睡眠记录出现 \(sleepStats.anxietyRecoveryCount) 次。")
            }
            let stillTiredCount = sleepStats.afterWakeCounts["仍然困", default: 0] + sleepStats.afterWakeCounts["头昏", default: 0]
            if stillTiredCount > 0 {
                lines.append("- 醒后仍困/头昏等状态出现 \(stillTiredCount) 次，可在复查时向医生反馈。")
            }
        }

        if medications.isEmpty {
            lines.append("- 当前时间范围内没有用药记录。")
        }

        if frictions.isEmpty {
            lines.append("- 当前时间范围内没有学习启动摩擦记录。")
        }

        return lines
    }

    private static func medicationRows(_ medications: [MedicationLog], redactionOptions: ExportRedactionOptions) -> [String] {
        let rows = medications
            .sorted { $0.time > $1.time }
            .prefix(20)
            .map { log in
                let medicineName = redactionOptions.hidesMedicineName ? "药物记录" : log.medicineName.markdownCellFallback
                let dose = redactionOptions.hidesDose ? "已隐藏" : log.doseText.markdownCellFallback
                let duration = log.sedationDurationHours.map { "\(formatNumber($0)) 小时" } ?? "未记录"
                let note = redactionOptions.hidesDetailedNotes ? "已隐藏" : log.note.markdownCellFallback
                return "| \(formatDateTime(log.time, redactionOptions: redactionOptions)) | \(medicineName) | \(dose) | \(log.reason.markdownCellFallback) | \(log.sedationLevel)/10 | \(duration) | \(formatList(log.sideEffects)) | \(note) |"
            }
        return rows.isEmpty ? ["| 暂无记录 | - | - | - | - | - | - | - |"] : rows
    }

    private static func episodeTimeline(_ episodes: [AnxietyEpisode], redactionOptions: ExportRedactionOptions) -> [String] {
        let lines = episodes
            .sorted { $0.startTime > $1.startTime }
            .prefix(20)
            .map { episode in
                let note = redactionOptions.hidesDetailedNotes ? "已隐藏" : episode.note.shortFallback
                return "- \(formatDateTime(episode.startTime, redactionOptions: redactionOptions))：强度 \(episode.intensity)/10；症状：\(formatList(episode.symptoms))；触发因素：\(formatList(episode.triggers))；应对方式：\(formatList(episode.copingActions))；是否服药：\(episode.medicationTaken ? "是" : "否")；备注：\(note)"
            }
        return lines.isEmpty ? ["- 暂无记录"] : lines
    }

    private static func recentFrictionSummaries(_ frictions: [StudyFrictionLog], redactionOptions: ExportRedactionOptions) -> [String] {
        let lines = frictions
            .sorted { $0.time > $1.time }
            .prefix(8)
            .map { log in
                let note = redactionOptions.hidesDetailedNotes ? "已隐藏" : log.note.shortFallback
                return "- \(formatDateTime(log.time, redactionOptions: redactionOptions))：\(log.subject ?? "未填科目")；原计划：\(log.plannedTask.markdownCellFallback)；最小动作：\(log.minimumNextStep.markdownCellFallback)；完成：\(log.completedMinimumStep ? "是" : "否")；备注：\(note)"
            }
        return lines.isEmpty ? ["- 暂无记录"] : lines
    }

    private static func doctorQuestions(
        episodeCount: Int,
        medicationCount: Int,
        fatigueRelatedCount: Int,
        topTriggers: [(String, Int)],
        topFrictions: [(String, Int)],
        sleepStats: SleepReportSummary
    ) -> [String] {
        var questions: [String] = [
            "- 可向医生确认：下一阶段复查前，哪些记录指标最值得继续保留？",
            "- 可向医生确认：当焦虑/惊恐发作时，哪些情况需要及时联系家人、医生或急救？",
            "- 可向医生反馈：睡眠、精力和启动困难之间是否需要继续观察？"
        ]

        if medicationCount > 0 {
            questions.append("- 可向医生确认：当前按医嘱用药后的困倦、注意力变化或白天影响，是否需要继续重点记录？")
            questions.append("- 可向医生确认：当前用药沟通表中的记录方式是否足够支持复查判断？")
        }

        if fatigueRelatedCount > 0 {
            questions.append("- 可向医生反馈：药后困倦/乏力出现 \(fatigueRelatedCount) 次，是否影响白天学习与生活？")
        }

        if sleepStats.sessionCount > 0 {
            questions.append("- 可向医生确认：白天困倦和用药时间是否需要向医生确认？")
            questions.append("- 可向医生确认：白天补觉较多是否与睡眠节律、药后反应或焦虑恢复有关？")
            questions.append("- 可向医生确认：醒后仍困、头昏是否需要在复查时重点反馈？")
        }

        if episodeCount > 0 {
            questions.append("- 可向医生反馈：近期焦虑/惊恐发作的频率、强度和触发因素，是否需要在复查时进一步评估？")
        }

        if let topTrigger = topTriggers.first {
            questions.append("- 可向医生确认：较常见触发因素「\(topTrigger.0)」是否需要补充更细的场景记录？")
        }

        if let topFriction = topFrictions.first {
            questions.append("- 可向医生确认：启动困难中较常见的「\(topFriction.0)」是否和睡眠、精力或药后状态有关？")
        }

        questions.append("- 可向医生确认：复查前如果出现明显不适，应该优先联系谁、如何描述记录？")
        return Array(questions.prefix(10))
    }

    private struct SleepReportSummary {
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
    }

    private static func sleepSummary(sleepSessions: [SleepSession], checkIns: [DailyCheckIn], rangeDays: Int) -> SleepReportSummary {
        let totalMinutes = SleepSessionAggregator.totalMinutes(sleepSessions)
        let daytimeSessions = sleepSessions.filter { SleepSessionOptions.isDaytimeSleepType($0.sleepType) }
        let daytimeMinutes = SleepSessionAggregator.daytimeMinutes(sleepSessions)
        let fallbackAverage = sleepSessions.isEmpty ? average(checkIns.map(\.sleepHours)) : 0
        let divisor = Double(max(rangeDays, 1))
        let afterWakeCounts = countItems(sleepSessions.flatMap(\.afterWakeState))

        return SleepReportSummary(
            sessionCount: sleepSessions.count,
            averageDailyTotalHours: sleepSessions.isEmpty ? fallbackAverage : Double(totalMinutes) / 60 / divisor,
            averageDailyDaytimeHours: Double(daytimeMinutes) / 60 / divisor,
            daytimeSessionCount: daytimeSessions.count,
            medicationSleepCount: sleepSessions.filter { $0.sleepType == "药后睡眠" || $0.relatedMedication }.count,
            anxietyRecoveryCount: sleepSessions.filter { $0.sleepType == "焦虑后恢复" || $0.relatedAnxiety }.count,
            averageSleepQuality: average(sleepSessions.map(\.sleepQuality)),
            averageWakeEnergy: average(sleepSessions.map(\.wakeEnergy)),
            preSleepTop: topItems(sleepSessions.flatMap(\.preSleepState), limit: 5),
            afterWakeTop: topItems(sleepSessions.flatMap(\.afterWakeState), limit: 5),
            afterWakeCounts: afterWakeCounts
        )
    }

    private static func sleepRecoverySection(stats: SleepReportSummary, redactionOptions: ExportRedactionOptions) -> [String] {
        var lines: [String] = [
            "- 睡眠记录数量：\(stats.sessionCount) 条",
            "- 平均每日睡眠总时长：\(formatNumber(stats.averageDailyTotalHours)) 小时",
            "- 平均每日白天睡眠时长：\(formatNumber(stats.averageDailyDaytimeHours)) 小时",
            "- 白天睡眠次数：\(stats.daytimeSessionCount) 次",
            "- 药后睡眠次数：\(stats.medicationSleepCount) 次",
            "- 焦虑后恢复睡眠次数：\(stats.anxietyRecoveryCount) 次",
            "- 平均睡眠质量：\(formatNumber(stats.averageSleepQuality))/10",
            "- 平均醒后精力：\(formatNumber(stats.averageWakeEnergy))/10",
            "- 常见入睡前状态 Top 5：\(formatTop(stats.preSleepTop))",
            "- 常见醒后状态 Top 5：\(formatTop(stats.afterWakeTop))",
            "- 睡眠记录用于观察状态和复查沟通，不构成医学判断。"
        ]

        if stats.sessionCount > 0 {
            if stats.daytimeSessionCount > 0 {
                lines.append("- 记录显示，白天睡眠多出现在白天补觉、药后睡眠或焦虑后恢复等相关记录中。")
            }
            if stats.medicationSleepCount > 0 {
                lines.append("- 药后睡眠记录出现 \(stats.medicationSleepCount) 次。")
            }
            let stillTiredCount = stats.afterWakeCounts["仍然困", default: 0] + stats.afterWakeCounts["头昏", default: 0]
            if stillTiredCount > 0 {
                lines.append("- 醒后仍困/头昏等状态出现 \(stillTiredCount) 次，可在复查时向医生反馈。")
            }
        }

        return lines
    }

    private static func completionRatio(_ frictions: [StudyFrictionLog]) -> String {
        guard !frictions.isEmpty else { return "暂无记录" }
        let completed = frictions.filter(\.completedMinimumStep).count
        return "\(completed)/\(frictions.count)（\(formatNumber(Double(completed) / Double(frictions.count) * 100))%）"
    }

    private static func average(_ values: [Int]) -> Double {
        guard !values.isEmpty else { return 0 }
        return Double(values.reduce(0, +)) / Double(values.count)
    }

    private static func average(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0 }
        return values.reduce(0, +) / Double(values.count)
    }

    private static func countItems(_ values: [String]) -> [String: Int] {
        values.reduce(into: [String: Int]()) { result, value in
            let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { return }
            result[trimmed, default: 0] += 1
        }
    }

    private static func formatTop(_ values: [(String, Int)]) -> String {
        guard !values.isEmpty else { return "暂无记录" }
        return values.map { "\($0.0)（\($0.1) 次）" }.joined(separator: "、")
    }

    private static func formatList(_ values: [String]) -> String {
        let cleaned = values.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
        return cleaned.isEmpty ? "未记录" : cleaned.joined(separator: "、")
    }

    private static func formatNumber(_ value: Double) -> String {
        String(format: "%.1f", value)
    }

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

    private static func formatDate(_ date: Date) -> String {
        dateFormatter.string(from: date)
    }

    private static func formatDateTime(_ date: Date, redactionOptions: ExportRedactionOptions) -> String {
        let formatter = redactionOptions.hidesExactTime ? dateOnlyFormatter : dateTimeFormatter
        return formatter.string(from: date)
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
}

private extension String {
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
