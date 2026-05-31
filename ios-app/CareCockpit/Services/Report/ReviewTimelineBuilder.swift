import Foundation

// C5 复查时间线：把「用药变更（DoseChange）+ 焦虑发作 + 复查节点」按时间先后并成一条纵向时间线。
// 纯描述、不连因果（R6）：只标事件类型、时间、要点。供报告 section 与独立时间线视图共用。
enum ReviewTimelineEventKind: String {
    case doseChange      // 用药变更
    case episode         // 焦虑/惊恐发作
    case doctorVisit     // 复查节点

    var label: String {
        switch self {
        case .doseChange: return "用药变更"
        case .episode: return "焦虑发作"
        case .doctorVisit: return "复查"
        }
    }

    var systemImage: String {
        switch self {
        case .doseChange: return "pills"
        case .episode: return "waveform.path.ecg"
        case .doctorVisit: return "stethoscope"
        }
    }
}

struct ReviewTimelineEvent: Identifiable, Equatable {
    let id: String
    let date: Date
    let kind: ReviewTimelineEventKind
    let title: String      // 事件主标题（如「调整为 1 片」「强度 8/10」）
    let detail: String     // 次要信息（如药名、症状）
    let line: String       // 报告用单行文案

    static func == (lhs: ReviewTimelineEvent, rhs: ReviewTimelineEvent) -> Bool {
        lhs.id == rhs.id && lhs.line == rhs.line
    }
}

enum ReviewTimelineBuilder {
    // 构建时间线事件，按时间倒序（最近的在前）。doseChanges/doctorVisitDate 可选，缺失即不出对应节点。
    static func build(
        data: ReportData,
        doseChanges: [DoseChange],
        doctorVisitDate: Date?,
        redactionOptions: ExportRedactionOptions
    ) -> [ReviewTimelineEvent] {
        var events: [ReviewTimelineEvent] = []

        // 用药变更：只纳入落在报告时间范围内的变更。
        let scopedDoseChanges = doseChanges.filter { $0.changedAt >= data.start && $0.changedAt <= data.now }
        for change in scopedDoseChanges {
            let medName = redactionOptions.hidesMedicineName ? "药物" : (change.item?.name ?? "药物").markdownCellFallback
            let dose = redactionOptions.hidesDose ? "已隐藏" : change.dose.markdownCellFallback
            let when = ReportFormatting.formatDateTime(change.changedAt, redactionOptions: redactionOptions)
            events.append(ReviewTimelineEvent(
                id: "dose-\(change.id.uuidString)",
                date: change.changedAt,
                kind: .doseChange,
                title: "调整为 \(dose)",
                detail: medName,
                line: "\(when)｜用药变更：\(medName) 调整为 \(dose)"
            ))
        }

        // 焦虑发作：取范围内发作，最多 20 条避免过长。
        for episode in data.episodes.sorted(by: { $0.startTime > $1.startTime }).prefix(20) {
            let when = ReportFormatting.formatDateTime(episode.startTime, redactionOptions: redactionOptions)
            let symptoms = ReportFormatting.formatList(episode.symptoms)
            events.append(ReviewTimelineEvent(
                id: "episode-\(episode.id.uuidString)",
                date: episode.startTime,
                kind: .episode,
                title: "强度 \(episode.intensity)/10",
                detail: symptoms,
                line: "\(when)｜焦虑发作：强度 \(episode.intensity)/10；症状：\(symptoms)"
            ))
        }

        // 复查节点：用户在提醒里设置的复查日期（可在未来），固定置于时间线。
        if let doctorVisitDate {
            let when = ReportFormatting.formatDateTime(doctorVisitDate, redactionOptions: redactionOptions)
            events.append(ReviewTimelineEvent(
                id: "visit-\(Int(doctorVisitDate.timeIntervalSince1970))",
                date: doctorVisitDate,
                kind: .doctorVisit,
                title: "复查",
                detail: "门诊复查",
                line: "\(when)｜复查：门诊复查节点"
            ))
        }

        // 时间倒序，同时间按事件类型稳定排序，保证可测。
        return events.sorted { lhs, rhs in
            if lhs.date != rhs.date { return lhs.date > rhs.date }
            return lhs.id < rhs.id
        }
    }
}
