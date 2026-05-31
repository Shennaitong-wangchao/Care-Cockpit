import Foundation

// MARK: - 叠合时间轴数据模型（B1）
// 把睡眠 / 发作 / 用药 / 每日状态归到同一条「日」轴上，供单一时间轴叠放展示。
// 纯展示用聚合，绝不连因果（R6）——只是把各类记录按日摆在一起，关联交给用户自己看、交给医生判断。

// 单日的叠合数据点。所有字段都是「这一天里发生了什么」的客观汇总。
struct OverlayDayPoint: Identifiable, Equatable {
    var id: Date { date }
    let date: Date              // 当日 0 点（归属日）
    let sleepHours: Double      // 当日总有效睡眠小时（睡眠条高度），无睡眠为 0
    let episodeCount: Int       // 当日发作次数（发作点）
    let medicationCount: Int    // 当日用药次数（用药点）
    let anxietyScore: Int?      // 当日 check-in 焦虑分（状态色带），无打卡为 nil

    var hasSleep: Bool { sleepHours > 0 }
    var hasEpisode: Bool { episodeCount > 0 }
    var hasMedication: Bool { medicationCount > 0 }
}

struct OverlayTimeline: Equatable {
    let days: [OverlayDayPoint]   // 按日期升序
    let range: DateRange

    var isEmpty: Bool {
        days.allSatisfy { !$0.hasSleep && !$0.hasEpisode && !$0.hasMedication && $0.anxietyScore == nil }
    }

    // 睡眠条 Y 轴上限：取窗内最大睡眠小时，至少 8 小时，避免空轴或单点过高。
    var sleepAxisMax: Double {
        max(8, days.map(\.sleepHours).max() ?? 0)
    }
}

// MARK: - OverlayTimelineAggregator
// 纯函数聚合：复用 SleepSessionAggregator 的归日口径（跨午夜归醒来日），
// 发作 / 用药按各自时间归日，check-in 按 date 归日。与 TrendAggregator 同口径，保证双端 / 跨视图一致（R9）。
enum OverlayTimelineAggregator {
    static func build(
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        sleepSessions: [SleepSession],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> OverlayTimeline {
        let dayList = days(in: range, now: now, calendar: calendar)

        let episodesByDay = Dictionary(grouping: episodes) { calendar.startOfDay(for: $0.startTime) }
        let medicationsByDay = Dictionary(grouping: medications) { calendar.startOfDay(for: $0.time) }
        let sleepByDay = SleepSessionAggregator.groupedByDay(sleepSessions, calendar: calendar)
        // 同一天多条 check-in 取最新（updatedAt 最大）的焦虑分，与 TrendAggregator 口径一致。
        let checkInsByDay = Dictionary(grouping: checkIns) { calendar.startOfDay(for: $0.date) }

        let points = dayList.map { day -> OverlayDayPoint in
            let totalSleepMinutes = SleepSessionAggregator.totalMinutes(sleepByDay[day] ?? [])
            let latestCheckIn = (checkInsByDay[day] ?? []).max { $0.updatedAt < $1.updatedAt }
            return OverlayDayPoint(
                date: day,
                sleepHours: Double(totalSleepMinutes) / 60.0,
                episodeCount: episodesByDay[day]?.count ?? 0,
                medicationCount: medicationsByDay[day]?.count ?? 0,
                anxietyScore: latestCheckIn.map(\.anxietyScore)
            )
        }

        return OverlayTimeline(days: points, range: range)
    }

    private static func days(in range: DateRange, now: Date, calendar: Calendar) -> [Date] {
        let start = range.startDate(now: now, calendar: calendar)
        return (0..<range.days).compactMap {
            calendar.date(byAdding: .day, value: $0, to: start)
        }
    }
}
