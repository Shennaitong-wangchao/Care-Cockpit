import Foundation

// AD4 管线「排版 + 渲染」阶段：每个临床 section 一个插件，实现 ReportSection。
// 报告临床结构（契约 §3b C1）：主诉摘要 → 数据范围 → 状态概览 → 复查时间线
// → 睡眠与恢复 → 用药沟通表 → 趋势摘要 → 焦虑发作时间线 → 学习启动摩擦 → 问诊清单 → 安全提示。
// 关键：所有 section 渲染出的字符串与重构前逐字一致，保证既有 ReportGenerator/DoctorVisitPacket 测试不破。
// 新增 section（主诉摘要、复查时间线）作为增强叠加，不替换旧内容。

// MARK: - 主诉摘要（新增：临床 30 秒抓重点）
struct ChiefComplaintSection: ReportSection {
    let heading = "主诉摘要"

    func render(in context: ReportRenderContext) -> [String] {
        let d = context.data
        var lines = ["## 主诉摘要"]
        lines.append("- 记录区间：\(d.range.title)，覆盖今日状态、焦虑/惊恐发作、用药、睡眠与学习启动摩擦。")
        lines.append("- 这段时间记录到焦虑/惊恐发作 \(d.episodeCount) 次，记录到的最高强度 \(d.maxIntensity)/10。")
        lines.append("- 常见症状：\(ReportFormatting.formatTop(d.topSymptoms))。")
        lines.append("- 常见触发场景：\(ReportFormatting.formatTop(d.topTriggers))。")
        lines.append("- 用药记录 \(d.medicationCount) 次，睡眠记录 \(d.sleepStats.sessionCount) 段。")
        lines.append("- 这份摘要只汇总个人记录，方便复查时快速了解近况，不含诊断或用药建议。")
        return lines
    }
}

// MARK: - 数据范围
struct DataRangeSection: ReportSection {
    let heading = "数据范围"

    func render(in context: ReportRenderContext) -> [String] {
        let d = context.data
        var lines = ["## 数据范围"]
        lines.append("- 时间范围：\(d.range.title)（\(ReportFormatting.formatDate(d.start)) - \(ReportFormatting.formatDate(d.now))）")
        lines.append("- 生成时间：\(ReportFormatting.formatDateTime(d.now, redactionOptions: context.redactionOptions))")
        lines.append("- 数据来源记录数量：今日状态 \(d.checkIns.count) 条，焦虑/惊恐发作 \(d.episodeCount) 条，用药 \(d.medicationCount) 条，学习启动摩擦 \(d.frictions.count) 条，睡眠记录 \(d.sleepStats.sessionCount) 条")
        lines.append("- 安全声明：\(AppConstants.medicalBoundaryNotice)")
        lines.append("- 隐私声明：\(AppConstants.privacyNote)")
        lines.append("- 脱敏状态：\(context.redactionOptions.isRedacted ? "部分敏感信息已隐藏" : "未隐藏")")
        return lines
    }
}

// MARK: - 状态概览
struct StatusOverviewSection: ReportSection {
    let heading = "状态概览"

    func render(in context: ReportRenderContext) -> [String] {
        let d = context.data
        var lines = ["## 状态概览"]
        lines.append("- 焦虑发作次数：\(d.episodeCount) 次")
        lines.append("- 最高焦虑强度：\(d.maxIntensity)/10")
        lines.append("- 平均焦虑强度：\(ReportFormatting.formatNumber(d.averageIntensity))/10")
        lines.append("- 用药次数：\(d.medicationCount) 次")
        lines.append("- 平均镇静程度：\(ReportFormatting.formatNumber(d.averageSedation))/10")
        lines.append("- 药后困倦/乏力记录次数：\(d.fatigueRelatedCount) 次")
        lines.append("- 平均睡眠时长：\(ReportFormatting.formatNumber(d.averageSleep)) 小时")
        lines.append("- 平均精力分：\(ReportFormatting.formatNumber(d.averageEnergy))/10")
        lines.append("- 启动困难平均分：\(ReportFormatting.formatNumber(d.averageStartupDifficulty))/10")
        lines.append("- 高频触发因素 Top 5：\(ReportFormatting.formatTop(d.topTriggers))")
        lines.append("- 高频症状 Top 5：\(ReportFormatting.formatTop(d.topSymptoms))")
        lines.append("- 高频启动摩擦 Top 5：\(ReportFormatting.formatTop(d.topFrictions))")
        return lines
    }
}

// MARK: - 睡眠与恢复
struct SleepRecoverySection: ReportSection {
    let heading = "睡眠与恢复"

    func isIncluded(in context: ReportRenderContext) -> Bool {
        context.includes(.sleep)
    }

    func render(in context: ReportRenderContext) -> [String] {
        let stats = context.data.sleepStats
        var lines = ["## 睡眠与恢复"]
        lines.append("- 睡眠记录数量：\(stats.sessionCount) 条")
        lines.append("- 平均每日睡眠总时长：\(ReportFormatting.formatNumber(stats.averageDailyTotalHours)) 小时")
        lines.append("- 平均每日白天睡眠时长：\(ReportFormatting.formatNumber(stats.averageDailyDaytimeHours)) 小时")
        lines.append("- 白天睡眠次数：\(stats.daytimeSessionCount) 次")
        lines.append("- 药后睡眠次数：\(stats.medicationSleepCount) 次")
        lines.append("- 焦虑后恢复睡眠次数：\(stats.anxietyRecoveryCount) 次")
        lines.append("- 平均睡眠质量：\(ReportFormatting.formatNumber(stats.averageSleepQuality))/10")
        lines.append("- 平均醒后精力：\(ReportFormatting.formatNumber(stats.averageWakeEnergy))/10")
        lines.append("- 常见入睡前状态 Top 5：\(ReportFormatting.formatTop(stats.preSleepTop))")
        lines.append("- 常见醒后状态 Top 5：\(ReportFormatting.formatTop(stats.afterWakeTop))")
        lines.append("- 睡眠记录只供观察和复诊沟通参考，不是医学判断。")

        if stats.sessionCount > 0 {
            if stats.daytimeSessionCount > 0 {
                lines.append("- 白天睡眠主要是补觉、药后睡眠或焦虑后恢复。")
            }
            if stats.medicationSleepCount > 0 {
                lines.append("- 药后睡眠记录了 \(stats.medicationSleepCount) 次。")
            }
            if stats.stillTiredCount > 0 {
                lines.append("- 醒来还觉得困或头昏的情况出现了 \(stats.stillTiredCount) 次，复诊时可以告诉医生。")
            }
        }

        return lines
    }
}

// MARK: - 趋势摘要
struct TrendSummarySection: ReportSection {
    let heading = "趋势摘要"

    func render(in context: ReportRenderContext) -> [String] {
        let d = context.data
        var lines = ["## 趋势摘要"]

        let highIntensityEpisodes = d.episodes.filter { $0.intensity >= 7 }
        if highIntensityEpisodes.isEmpty {
            lines.append("- 这段时间没有记录到 7 分及以上的焦虑发作。")
        } else {
            let periods = ReportFormatting.topItems(
                highIntensityEpisodes.map { ReportFormatting.periodLabel(for: $0.startTime, calendar: d.calendar) },
                limit: 3
            )
            lines.append("- 焦虑比较高的时候多出现在：\(ReportFormatting.formatTop(periods))。")
        }

        lines.append("- 比较常遇到的触发因素有：\(ReportFormatting.formatTop(d.topTriggers))。")
        lines.append("- 启动困难时常见的原因有：\(ReportFormatting.formatTop(d.topFrictions))。")
        lines.append("- 记录了 \(d.fatigueRelatedCount) 次用药后困倦或乏力。")

        if !d.checkIns.isEmpty {
            lines.append("- 记录了 \(d.checkIns.count) 条状态，方便和医生沟通。")
        }

        let stats = d.sleepStats
        if stats.sessionCount > 0 {
            lines.append("- 记录了 \(stats.sessionCount) 段睡眠，白天小睡 \(stats.daytimeSessionCount) 次。")
            if stats.medicationSleepCount > 0 {
                lines.append("- 药后睡眠记录了 \(stats.medicationSleepCount) 次。")
            }
            if stats.anxietyRecoveryCount > 0 {
                lines.append("- 焦虑后恢复睡眠记录了 \(stats.anxietyRecoveryCount) 次。")
            }
            if stats.stillTiredCount > 0 {
                lines.append("- 醒来还觉得困或头昏的情况出现了 \(stats.stillTiredCount) 次，复诊时可以告诉医生。")
            }
        }

        if d.medications.isEmpty {
            lines.append("- 这段时间还没有用药记录。")
        }

        if d.frictions.isEmpty {
            lines.append("- 这段时间还没有启动困难的记录。")
        }

        return lines
    }
}

// MARK: - 用药沟通表
struct MedicationTableSection: ReportSection {
    let heading = "用药记录"

    func isIncluded(in context: ReportRenderContext) -> Bool {
        context.includes(.medication)
    }

    func render(in context: ReportRenderContext) -> [String] {
        let redaction = context.redactionOptions
        var lines = ["## 用药记录"]
        lines.append("下面的用药记录只供参考，不能替代医生的建议。")
        lines.append("")
        lines.append("| 时间 | 药名 | 剂量文本 | 原因 | 镇静程度 | 镇静持续时间 | 副作用 | 备注 |")
        lines.append("| --- | --- | --- | --- | --- | --- | --- | --- |")

        let rows = context.data.medications
            .sorted { $0.time > $1.time }
            .prefix(20)
            .map { log -> String in
                let medicineName = redaction.hidesMedicineName ? "药物记录" : log.medicineName.markdownCellFallback
                let dose = redaction.hidesDose ? "已隐藏" : log.doseText.markdownCellFallback
                let duration = log.sedationDurationHours.map { "\(ReportFormatting.formatNumber($0)) 小时" } ?? "未记录"
                let note = redaction.hidesDetailedNotes ? "已隐藏" : log.note.markdownCellFallback
                return "| \(ReportFormatting.formatDateTime(log.time, redactionOptions: redaction)) | \(medicineName) | \(dose) | \(log.reason.markdownCellFallback) | \(log.sedationLevel)/10 | \(duration) | \(ReportFormatting.formatList(log.sideEffects)) | \(note) |"
            }
        lines.append(contentsOf: rows.isEmpty ? ["| 暂无记录 | - | - | - | - | - | - | - |"] : Array(rows))
        return lines
    }
}

// MARK: - 焦虑发作时间线
struct EpisodeTimelineSection: ReportSection {
    let heading = "焦虑发作时间线"

    func isIncluded(in context: ReportRenderContext) -> Bool {
        context.includes(.anxiety)
    }

    func render(in context: ReportRenderContext) -> [String] {
        let redaction = context.redactionOptions
        var lines = ["## 焦虑发作时间线"]
        let rows = context.data.episodes
            .sorted { $0.startTime > $1.startTime }
            .prefix(20)
            .map { episode -> String in
                let note = redaction.hidesDetailedNotes ? "已隐藏" : episode.note.shortFallback
                return "- \(ReportFormatting.formatDateTime(episode.startTime, redactionOptions: redaction))：强度 \(episode.intensity)/10；症状：\(ReportFormatting.formatList(episode.symptoms))；触发因素：\(ReportFormatting.formatList(episode.triggers))；应对方式：\(ReportFormatting.formatList(episode.copingActions))；是否服药：\(episode.medicationTaken ? "是" : "否")；备注：\(note)"
            }
        lines.append(contentsOf: rows.isEmpty ? ["- 暂无记录"] : Array(rows))
        return lines
    }
}

// MARK: - 学习启动摩擦摘要
struct StudyFrictionSection: ReportSection {
    let heading = "学习启动摩擦摘要"

    func isIncluded(in context: ReportRenderContext) -> Bool {
        context.includes(.friction)
    }

    func render(in context: ReportRenderContext) -> [String] {
        let d = context.data
        let redaction = context.redactionOptions
        var lines = ["## 学习启动摩擦摘要"]
        lines.append("- 高频摩擦类型：\(ReportFormatting.formatTop(d.topFrictions))")
        lines.append("- 常见最小动作：\(ReportFormatting.formatTop(ReportFormatting.topItems(d.frictions.map(\.minimumNextStep), limit: 5)))")
        lines.append("- 最小动作完成比例：\(d.minimumStepCompletionRatio)")
        lines.append("- 启动困难是状态信号，不是人格评价。")
        lines.append("")
        lines.append("### 最近记录摘要")

        let rows = d.frictions
            .sorted { $0.time > $1.time }
            .prefix(8)
            .map { log -> String in
                let note = redaction.hidesDetailedNotes ? "已隐藏" : log.note.shortFallback
                return "- \(ReportFormatting.formatDateTime(log.time, redactionOptions: redaction))：\(log.subject ?? "未填科目")；原计划：\(log.plannedTask.markdownCellFallback)；最小动作：\(log.minimumNextStep.markdownCellFallback)；完成：\(log.completedMinimumStep ? "是" : "否")；备注：\(note)"
            }
        lines.append(contentsOf: rows.isEmpty ? ["- 暂无记录"] : Array(rows))
        return lines
    }
}

// MARK: - 复查问题清单（模板化转介语言，守 R5/R6）
struct DoctorQuestionsSection: ReportSection {
    let heading = "复查问题清单"

    func render(in context: ReportRenderContext) -> [String] {
        var lines = ["## 复查问题清单"]
        lines.append(contentsOf: ReportDoctorQuestions.questions(for: context.data))
        return lines
    }
}

// MARK: - 复查时间线（C5：用药变更 + 发作 + 复查节点的纵向时间线）
// 注：这里只汇总「时间线事件」的紧凑视图，作为状态概览后的临床增强；不引入新模型。
struct ReviewTimelineSection: ReportSection {
    let heading = "复查时间线"
    private let doseChanges: [DoseChange]
    private let doctorVisitDate: Date?

    init(doseChanges: [DoseChange] = [], doctorVisitDate: Date? = nil) {
        self.doseChanges = doseChanges
        self.doctorVisitDate = doctorVisitDate
    }

    func render(in context: ReportRenderContext) -> [String] {
        let events = ReviewTimelineBuilder.build(
            data: context.data,
            doseChanges: doseChanges,
            doctorVisitDate: doctorVisitDate,
            redactionOptions: context.redactionOptions
        )
        var lines = ["## 复查时间线"]
        if events.isEmpty {
            lines.append("- 暂无可整理的时间线事件。")
        } else {
            lines.append(contentsOf: events.map { "- \($0.line)" })
        }
        lines.append("- 时间线只摆事实，先后顺序不代表因果。")
        return lines
    }
}

// MARK: - 安全提示
struct SafetyNoticeSection: ReportSection {
    let heading = "安全声明"

    func render(in context: ReportRenderContext) -> [String] {
        [
            "## 安全声明",
            "- \(AppConstants.medicalBoundaryNotice)",
            "- \(AppConstants.urgentHelpNotice)",
            "- 以上内容来自个人记录，仅供复查沟通参考。"
        ]
    }
}


