import XCTest
import SwiftData
@testable import CareCockpit

final class MedicationItemTests: XCTestCase {
    @MainActor
    private func makeContainer() throws -> ModelContainer {
        let schema = Schema([MedicationItem.self, DoseChange.self])
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: true)
        return try ModelContainer(for: schema, configurations: [configuration])
    }

    @MainActor
    func testApplyDoseAppendsHistoryWhenDoseChanges() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let item = MedicationItem(name: "劳拉西泮", currentDose: "1片")
        context.insert(item)
        if let first = item.applyDose("1片") { context.insert(first) }

        // 改成新用量应追加一条历史。
        if let change = item.applyDose("0.5片") { context.insert(change) }
        try context.save()

        XCTAssertEqual(item.currentDose, "0.5片")
        XCTAssertEqual(item.sortedDoseHistory.map(\.dose), ["1片", "0.5片"])
    }

    @MainActor
    func testApplyDoseDoesNotDuplicateWhenUnchanged() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let item = MedicationItem(name: "舍曲林", currentDose: "1片")
        context.insert(item)
        if let first = item.applyDose("1片") { context.insert(first) }

        // 用量没变，不应追加新历史。
        let change = item.applyDose("1片")
        try context.save()

        XCTAssertNil(change)
        XCTAssertEqual(item.sortedDoseHistory.count, 1)
    }

    @MainActor
    func testApplyDoseTrimsWhitespace() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let item = MedicationItem(name: "喹硫平")
        context.insert(item)

        if let change = item.applyDose("  半片  ") { context.insert(change) }
        try context.save()

        XCTAssertEqual(item.currentDose, "半片")
        XCTAssertEqual(item.sortedDoseHistory.first?.dose, "半片")
    }

    @MainActor
    func testArchivePreservesDoseHistory() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let item = MedicationItem(name: "丙戊酸镁", currentDose: "1片")
        context.insert(item)
        if let first = item.applyDose("2片") { context.insert(first) }
        if let second = item.applyDose("1片") { context.insert(second) }
        try context.save()

        // 归档不删历史。
        item.isArchived = true
        try context.save()

        XCTAssertTrue(item.isArchived)
        XCTAssertEqual(item.sortedDoseHistory.map(\.dose), ["2片", "1片"])
    }

    @MainActor
    func testDeletingItemCascadesDoseChanges() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let item = MedicationItem(name: "劳拉西泮", currentDose: "1片")
        context.insert(item)
        if let first = item.applyDose("1片") { context.insert(first) }
        if let second = item.applyDose("0.5片") { context.insert(second) }
        try context.save()

        context.delete(item)
        try context.save()

        let remainingChanges = try context.fetch(FetchDescriptor<DoseChange>())
        XCTAssertEqual(remainingChanges.count, 0)
    }

    func testDoseValueParserExtractsNumbers() {
        XCTAssertEqual(DoseValueParser.value(from: "0.5片"), 0.5)
        XCTAssertEqual(DoseValueParser.value(from: "25片"), 25)
        XCTAssertEqual(DoseValueParser.value(from: "0.25g 每晚一次"), 0.25)
        XCTAssertEqual(DoseValueParser.value(from: "100"), 100)
    }

    func testDoseValueParserReturnsNilForNonNumeric() {
        XCTAssertNil(DoseValueParser.value(from: "按医嘱"))
        XCTAssertNil(DoseValueParser.value(from: ""))
        XCTAssertNil(DoseValueParser.value(from: "每晚一次"))
    }
}
