import Foundation

// 睡眠记录的统计与归日逻辑集中在这里，避免 Dashboard、趋势、复查包各算各的。
enum SleepSessionAggregator {
    // 归日口径：跨午夜睡眠按醒来时间归日（昨夜 23:00 睡、今早 07:00 醒，算今天）。
    // 没有结束时间时回退到开始时间。
    // 边界：醒来时间正好是午夜整点（00:00:00）时归到前一天——这一觉在午夜结束，属于前夜。
    static func attributionDate(for session: SleepSession, calendar: Calendar = .current) -> Date {
        let reference = session.endTime ?? session.startTime
        let dayStart = calendar.startOfDay(for: reference)
        if session.endTime != nil, reference == dayStart {
            return calendar.date(byAdding: .day, value: -1, to: dayStart) ?? dayStart
        }
        return dayStart
    }

    static func sessions(
        on day: Date,
        from sessions: [SleepSession],
        calendar: Calendar = .current
    ) -> [SleepSession] {
        let target = calendar.startOfDay(for: day)
        return sessions.filter { calendar.isDate(attributionDate(for: $0, calendar: calendar), inSameDayAs: target) }
    }

    static func sessions(
        in range: DateRange,
        from sessions: [SleepSession],
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> [SleepSession] {
        let start = range.startDate(now: now, calendar: calendar)
        let end = calendar.startOfDay(for: now)
        return sessions.filter { session in
            let day = attributionDate(for: session, calendar: calendar)
            return day >= start && day <= end
        }
    }

    static func groupedByDay(
        _ sessions: [SleepSession],
        calendar: Calendar = .current
    ) -> [Date: [SleepSession]] {
        Dictionary(grouping: sessions) { attributionDate(for: $0, calendar: calendar) }
    }

    static func totalMinutes(_ sessions: [SleepSession]) -> Int {
        sessions.compactMap(\.effectiveDurationMinutes).reduce(0, +)
    }

    static func daytimeMinutes(_ sessions: [SleepSession]) -> Int {
        sessions
            .filter { SleepSessionOptions.isDaytimeSleepType($0.sleepType) }
            .compactMap(\.effectiveDurationMinutes)
            .reduce(0, +)
    }

    static func latest(_ sessions: [SleepSession]) -> SleepSession? {
        sessions.max { ($0.endTime ?? $0.startTime) < ($1.endTime ?? $1.startTime) }
    }
}
