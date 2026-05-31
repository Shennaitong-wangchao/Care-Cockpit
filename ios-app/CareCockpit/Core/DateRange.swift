import Foundation

enum DateRange: String, CaseIterable, Identifiable {
    case last7
    case last14
    case last30

    var id: String { rawValue }

    var title: String {
        switch self {
        case .last7:
            return "最近 7 天"
        case .last14:
            return "最近 14 天"
        case .last30:
            return "最近 30 天"
        }
    }

    var days: Int {
        switch self {
        case .last7:
            return 7
        case .last14:
            return 14
        case .last30:
            return 30
        }
    }

    func startDate(now: Date = Date(), calendar: Calendar = .current) -> Date {
        let today = calendar.startOfDay(for: now)
        return calendar.date(byAdding: .day, value: -(days - 1), to: today) ?? today
    }
}

