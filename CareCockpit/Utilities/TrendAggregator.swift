import Foundation

struct DailyTrendPoint: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    let anxietyScore: Double?
    let energyScore: Double?
    let startupDifficulty: Double?
    let sleepHours: Double?
}

struct EpisodeTrendPoint: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    let count: Int
    let maxIntensity: Int
}

struct MedicationTrendPoint: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    let count: Int
    let averageSedation: Double
}

struct StudyFrictionTrendPoint: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    let count: Int
}

struct TrendSummary {
    let dailyScores: [DailyTrendPoint]
    let episodes: [EpisodeTrendPoint]
    let medications: [MedicationTrendPoint]
    let studyFrictions: [StudyFrictionTrendPoint]
    let topFrictionTypes: [(String, Int)]
}

enum TrendAggregator {
    static func aggregate(
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        frictions: [StudyFrictionLog],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> TrendSummary {
        let days = days(in: range, now: now, calendar: calendar)
        let daySet = Set(days)

        let checkInsByDay = Dictionary(grouping: checkIns) { calendar.startOfDay(for: $0.date) }
        let episodesByDay = Dictionary(grouping: episodes) { calendar.startOfDay(for: $0.startTime) }
        let medicationsByDay = Dictionary(grouping: medications) { calendar.startOfDay(for: $0.time) }
        let frictionsByDay = Dictionary(grouping: frictions) { calendar.startOfDay(for: $0.time) }

        let dailyScores = days.map { day -> DailyTrendPoint in
            let records = (checkInsByDay[day] ?? []).sorted { $0.updatedAt > $1.updatedAt }
            let latest = records.first
            return DailyTrendPoint(
                date: day,
                anxietyScore: latest.map { Double($0.anxietyScore) },
                energyScore: latest.map { Double($0.energyScore) },
                startupDifficulty: latest.map { Double($0.startupDifficulty) },
                sleepHours: latest?.sleepHours
            )
        }

        let episodePoints = days.map { day -> EpisodeTrendPoint in
            let records = episodesByDay[day] ?? []
            return EpisodeTrendPoint(
                date: day,
                count: records.count,
                maxIntensity: records.map(\.intensity).max() ?? 0
            )
        }

        let medicationPoints = days.map { day -> MedicationTrendPoint in
            let records = medicationsByDay[day] ?? []
            return MedicationTrendPoint(
                date: day,
                count: records.count,
                averageSedation: average(records.map(\.sedationLevel))
            )
        }

        let frictionPoints = days.map { day -> StudyFrictionTrendPoint in
            StudyFrictionTrendPoint(date: day, count: frictionsByDay[day]?.count ?? 0)
        }

        let scopedFrictionTags = frictions
            .filter { daySet.contains(calendar.startOfDay(for: $0.time)) }
            .flatMap(\.frictionTypes)

        return TrendSummary(
            dailyScores: dailyScores,
            episodes: episodePoints,
            medications: medicationPoints,
            studyFrictions: frictionPoints,
            topFrictionTypes: topThree(scopedFrictionTags)
        )
    }

    static func topThree(_ values: [String]) -> [(String, Int)] {
        let counts = values.reduce(into: [String: Int]()) { result, value in
            let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { return }
            result[trimmed, default: 0] += 1
        }

        return counts.sorted { lhs, rhs in
            if lhs.value == rhs.value {
                return lhs.key < rhs.key
            }
            return lhs.value > rhs.value
        }
        .prefix(3)
        .map { ($0.key, $0.value) }
    }

    private static func days(in range: DateRange, now: Date, calendar: Calendar) -> [Date] {
        let start = range.startDate(now: now, calendar: calendar)
        return (0..<range.days).compactMap {
            calendar.date(byAdding: .day, value: $0, to: start)
        }
    }

    private static func average(_ values: [Int]) -> Double {
        guard !values.isEmpty else { return 0 }
        return Double(values.reduce(0, +)) / Double(values.count)
    }
}

