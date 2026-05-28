import XCTest
@testable import CareCockpit

final class DateRangeTests: XCTestCase {
    private let calendar = Calendar(identifier: .gregorian)
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    func testLast7StartDateIncludesTodayAndPreviousSixDays() {
        let start = DateRange.last7.startDate(now: now, calendar: calendar)
        let diff = calendar.dateComponents([.day], from: start, to: calendar.startOfDay(for: now)).day
        XCTAssertEqual(diff, 6)
    }

    func testLast14StartDateIncludesFourteenDays() {
        let start = DateRange.last14.startDate(now: now, calendar: calendar)
        let diff = calendar.dateComponents([.day], from: start, to: calendar.startOfDay(for: now)).day
        XCTAssertEqual(diff, 13)
    }

    func testDateRangeTitlesAreChinese() {
        XCTAssertEqual(DateRange.last7.title, "最近 7 天")
        XCTAssertEqual(DateRange.last14.title, "最近 14 天")
        XCTAssertEqual(DateRange.last30.title, "最近 30 天")
    }
}
