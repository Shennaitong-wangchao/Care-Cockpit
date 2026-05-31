import Foundation

// C2 临床友好可视化的数据层（纯函数，可单测）：给医生 30 秒抓重点的三组数据。
//  1) 发作频率热力：按「星期 × 周」网格统计每日发作次数。
//  2) 用药变更时间线：DoseChange 按时间排列（复用 C5 builder 的 doseChange 事件，这里独立给出值序列）。
//  3) 睡眠-状态对照缩略：复用 TrendAggregator 的每日睡眠时长 + 焦虑分。
// 纯描述、不连因果（R6）。

// 热力单元：某一天的发作次数与最高强度。
struct EpisodeHeatCell: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    let count: Int
    let maxIntensity: Int
}

// 用药变更点：解析出的数值（无法解析为 nil，如「按医嘱」）+ 原始剂量文本。
struct DoseTimelinePoint: Identifiable, Equatable {
    var id: Date { changedAt }
    let changedAt: Date
    let medicineName: String
    let doseText: String
    let doseValue: Double?
}

// 睡眠-状态对照缩略点。
struct SleepStateThumbPoint: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    let sleepHours: Double
    let anxietyScore: Double?
}

struct ClinicalVisualizationData {
    let heatCells: [EpisodeHeatCell]
    let doseTimeline: [DoseTimelinePoint]
    let sleepStateThumb: [SleepStateThumbPoint]
}

enum ClinicalVisualizationBuilder {
    static func build(
        episodes: [AnxietyEpisode],
        checkIns: [DailyCheckIn],
        medications: [MedicationLog],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession],
        doseChanges: [DoseChange],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> ClinicalVisualizationData {
        let trend = TrendAggregator.aggregate(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: range,
            now: now,
            calendar: calendar
        )

        // 1) 热力：直接复用趋势的每日发作点（已按天对齐 range）。
        let heatCells = trend.episodes.map {
            EpisodeHeatCell(date: $0.date, count: $0.count, maxIntensity: $0.maxIntensity)
        }

        // 2) 用药变更时间线：范围内 DoseChange，按时间升序。
        let start = range.startDate(now: now, calendar: calendar)
        let doseTimeline = doseChanges
            .filter { $0.changedAt >= start && $0.changedAt <= now }
            .sorted { $0.changedAt < $1.changedAt }
            .map { change in
                DoseTimelinePoint(
                    changedAt: change.changedAt,
                    medicineName: change.item?.name ?? "药物",
                    doseText: change.dose,
                    doseValue: DoseValueParser.value(from: change.dose)
                )
            }

        // 3) 睡眠-状态对照：复用每日趋势点（睡眠时长 + 焦虑分）。
        let sleepStateThumb = trend.dailyScores.map { point in
            SleepStateThumbPoint(
                date: point.date,
                sleepHours: point.sleepHours ?? 0,
                anxietyScore: point.anxietyScore
            )
        }

        return ClinicalVisualizationData(
            heatCells: heatCells,
            doseTimeline: doseTimeline,
            sleepStateThumb: sleepStateThumb
        )
    }
}
