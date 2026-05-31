import XCTest
@testable import CareCockpit

// TagFilterService 测试（B6）：标签汇总去重排序、归一化匹配、OR 过滤、空筛选返回全部。
final class TagFilterServiceTests: XCTestCase {

    // MARK: - collect 汇总去重与排序

    // 按频次降序，同频按字典序升序。
    func testCollectOrdersByFrequencyThenAlphabetical() {
        let lists = [
            ["考试周", "熬夜"],
            ["考试周", "来例假"],
            ["考试周"],
            ["熬夜"]
        ]
        // 考试周 3、熬夜 2、来例假 1。
        XCTAssertEqual(TagFilterService.collect(lists), ["考试周", "熬夜", "来例假"])
    }

    // 同条记录内重复标签只计一次。
    func testCollectDeduplicatesWithinSingleRecord() {
        let lists = [["焦虑", "焦虑", "焦虑"], ["平静"]]
        // 两个都各 1 次，按字典序。
        XCTAssertEqual(TagFilterService.collect(lists), ["平静", "焦虑"])
    }

    // 空白与首尾空格被归一化/丢弃。
    func testCollectTrimsAndDropsBlank() {
        let lists = [[" 考试周 ", "", "   "], ["考试周"]]
        XCTAssertEqual(TagFilterService.collect(lists), ["考试周"])
    }

    // MARK: - matches 匹配语义

    // 空选集 = 不筛选，恒命中。
    func testMatchesEmptySelectionAlwaysTrue() {
        XCTAssertTrue(TagFilterService.matches(recordTags: [], selected: []))
        XCTAssertTrue(TagFilterService.matches(recordTags: ["a"], selected: []))
    }

    // OR 语义：任一选中标签出现即命中。
    func testMatchesOrSemantics() {
        let selected: Set<String> = ["考试周", "来例假"]
        XCTAssertTrue(TagFilterService.matches(recordTags: ["熬夜", "考试周"], selected: selected))
        XCTAssertFalse(TagFilterService.matches(recordTags: ["熬夜"], selected: selected))
    }

    // 匹配在 trim 后做，首尾空格不影响命中。
    func testMatchesIsWhitespaceInsensitive() {
        XCTAssertTrue(TagFilterService.matches(recordTags: [" 考试周"], selected: [" 考试周 "]))
    }

    // MARK: - filter 泛型过滤

    func testFilterReturnsAllWhenNoSelection() {
        let records = [["a"], ["b"], []]
        let result = TagFilterService.filter(records, selected: []) { $0 }
        XCTAssertEqual(result.count, 3)
    }

    func testFilterKeepsOnlyMatching() {
        let records = [["考试周"], ["熬夜"], ["考试周", "来例假"]]
        let result = TagFilterService.filter(records, selected: ["考试周"]) { $0 }
        XCTAssertEqual(result.count, 2)
        XCTAssertEqual(result, [["考试周"], ["考试周", "来例假"]])
    }
}
