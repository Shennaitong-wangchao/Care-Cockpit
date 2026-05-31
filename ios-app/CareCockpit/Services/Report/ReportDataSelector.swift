import Foundation

// AD4 管线「选数据」阶段：按时间范围过滤五类记录，并做与原 ReportGenerator 完全一致的预聚合。
// 纯函数、可单测；脱敏在渲染阶段按 ExportRedactionOptions 处理，这里只负责取数与统计。
enum ReportDataSelector {
    static func select(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession],
        range: DateRange,
        now: Date,
        calendar: Calendar
    ) -> ReportData {
        let start = range.startDate(now: now, calendar: calendar)
        let scopedEpisodes = episodes.filter { $0.startTime >= start && $0.startTime <= now }
        let scopedMedications = medications.filter { $0.time >= start && $0.time <= now }
        let scopedCheckIns = checkIns.filter { $0.date >= start && $0.date <= now }
        let scopedFrictions = frictions.filter { $0.time >= start && $0.time <= now }
        let scopedSleepSessions = SleepSessionAggregator.sessions(in: range, from: sleepSessions, now: now, calendar: calendar)

        let topTriggers = ReportFormatting.topItems(scopedEpisodes.flatMap(\.triggers), limit: 5)
        let topSymptoms = ReportFormatting.topItems(scopedEpisodes.flatMap(\.symptoms), limit: 5)
        let fatigueRelatedCount = scopedMedications.filter { log in
            let sideEffects = Set(log.sideEffects)
            return sideEffects.contains("困倦") || sideEffects.contains("乏力")
        }.count

        let sleepStats = sleepSummary(
            sleepSessions: scopedSleepSessions,
            checkIns: scopedCheckIns,
            rangeDays: range.days
        )
        let topFrictions = ReportFormatting.topItems(scopedFrictions.flatMap(\.frictionTypes), limit: 5)

        return ReportData(
            range: range,
            now: now,
            start: start,
            calendar: calendar,
            episodes: scopedEpisodes,
            medications: scopedMedications,
            checkIns: scopedCheckIns,
            frictions: scopedFrictions,
            sleepSessions: scopedSleepSessions,
            episodeCount: scopedEpisodes.count,
            maxIntensity: scopedEpisodes.map(\.intensity).max() ?? 0,
            averageIntensity: ReportFormatting.average(scopedEpisodes.map(\.intensity)),
            topTriggers: topTriggers,
            topSymptoms: topSymptoms,
            medicationCount: scopedMedications.count,
            averageSedation: ReportFormatting.average(scopedMedications.map(\.sedationLevel)),
            fatigueRelatedCount: fatigueRelatedCount,
            sleepStats: sleepStats,
            averageSleep: sleepStats.averageDailyTotalHours,
            averageEnergy: ReportFormatting.average(scopedCheckIns.map(\.energyScore)),
            averageStartupDifficulty: ReportFormatting.average(scopedCheckIns.map(\.startupDifficulty)),
            topFrictions: topFrictions,
            minimumStepCompletionRatio: completionRatio(scopedFrictions)
        )
    }

    private static func sleepSummary(
        sleepSessions: [SleepSession],
        checkIns: [DailyCheckIn],
        rangeDays: Int
    ) -> SleepReportSummary {
        let totalMinutes = SleepSessionAggregator.totalMinutes(sleepSessions)
        let daytimeSessions = sleepSessions.filter { SleepSessionOptions.isDaytimeSleepType($0.sleepType) }
        let daytimeMinutes = SleepSessionAggregator.daytimeMinutes(sleepSessions)
        let fallbackAverage = sleepSessions.isEmpty ? ReportFormatting.average(checkIns.map(\.sleepHours)) : 0
        let divisor = Double(max(rangeDays, 1))
        let afterWakeCounts = ReportFormatting.countItems(sleepSessions.flatMap(\.afterWakeState))

        return SleepReportSummary(
            sessionCount: sleepSessions.count,
            averageDailyTotalHours: sleepSessions.isEmpty ? fallbackAverage : Double(totalMinutes) / 60 / divisor,
            averageDailyDaytimeHours: Double(daytimeMinutes) / 60 / divisor,
            daytimeSessionCount: daytimeSessions.count,
            medicationSleepCount: sleepSessions.filter { $0.sleepType == "药后睡眠" || $0.relatedMedication }.count,
            anxietyRecoveryCount: sleepSessions.filter { $0.sleepType == "焦虑后恢复" || $0.relatedAnxiety }.count,
            averageSleepQuality: ReportFormatting.average(sleepSessions.map(\.sleepQuality)),
            averageWakeEnergy: ReportFormatting.average(sleepSessions.map(\.wakeEnergy)),
            preSleepTop: ReportFormatting.topItems(sleepSessions.flatMap(\.preSleepState), limit: 5),
            afterWakeTop: ReportFormatting.topItems(sleepSessions.flatMap(\.afterWakeState), limit: 5),
            afterWakeCounts: afterWakeCounts
        )
    }

    private static func completionRatio(_ frictions: [StudyFrictionLog]) -> String {
        guard !frictions.isEmpty else { return "暂无记录" }
        let completed = frictions.filter(\.completedMinimumStep).count
        return "\(completed)/\(frictions.count)（\(ReportFormatting.formatNumber(Double(completed) / Double(frictions.count) * 100))%）"
    }
}
