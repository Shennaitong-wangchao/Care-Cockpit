import XCTest
@testable import CareCockpit

final class SafetyCardOrganizerTests: XCTestCase {

    // MARK: - 排序

    func testSortedBySortOrderThenCreatedAt() {
        let base = Date(timeIntervalSince1970: 1_000)
        let a = SafetyCard(title: "A", sortOrder: 2, createdAt: base)
        let b = SafetyCard(title: "B", sortOrder: 1, createdAt: base.addingTimeInterval(10))
        let c = SafetyCard(title: "C", sortOrder: 1, createdAt: base) // 同 sortOrder，createdAt 更早 → 排前
        let sorted = SafetyCardOrganizer.sorted([a, b, c])
        XCTAssertEqual(sorted.map(\.title), ["C", "B", "A"])
    }

    func testSortedEmpty() {
        XCTAssertTrue(SafetyCardOrganizer.sorted([]).isEmpty)
    }

    // MARK: - 分组

    func testGroupedByTriggerTags() {
        let c1 = SafetyCard(title: "深呼吸", triggerTags: ["焦虑发作"], sortOrder: 0)
        let c2 = SafetyCard(title: "找妈妈", triggerTags: ["紧急求助", "焦虑发作"], sortOrder: 1)
        let c3 = SafetyCard(title: "无标签", triggerTags: [], sortOrder: 2)

        let groups = SafetyCardOrganizer.grouped([c1, c2, c3])
        let dict = Dictionary(uniqueKeysWithValues: groups.map { ($0.tag, $0.cards.map(\.title)) })

        XCTAssertEqual(dict["焦虑发作"], ["深呼吸", "找妈妈"])
        XCTAssertEqual(dict["紧急求助"], ["找妈妈"])
        XCTAssertEqual(dict[SafetyCardOrganizer.untaggedGroupName], ["无标签"])
    }

    func testUntaggedGroupSortsLast() {
        let tagged = SafetyCard(title: "有标签", triggerTags: ["睡不着"], sortOrder: 1)
        let untagged = SafetyCard(title: "无标签", triggerTags: [], sortOrder: 0)
        let groups = SafetyCardOrganizer.grouped([untagged, tagged])
        XCTAssertEqual(groups.last?.tag, SafetyCardOrganizer.untaggedGroupName)
    }

    // MARK: - 旧计划迁移

    func testMigrateSkipsWhenCardsExist() {
        let plan = SafetyPlanDTO(neededHelpDuringAnxiety: "陪我")
        let existing = [SafetyCard(title: "已有")]
        XCTAssertTrue(SafetyCardOrganizer.migrate(from: plan, existingCards: existing).isEmpty)
    }

    func testMigrateSkipsEmptyPlan() {
        // 全空计划（注意 SafetyPlanDTO 默认带 grounding/安全句子，需显式清空判断 isEmpty）。
        let plan = SafetyPlanDTO(groundingSteps: "", safetySentence: "")
        XCTAssertTrue(plan.isEmpty)
        XCTAssertTrue(SafetyCardOrganizer.migrate(from: plan, existingCards: []).isEmpty)
    }

    func testMigrateOnlyNonEmptyFields() {
        let plan = SafetyPlanDTO(
            neededHelpDuringAnxiety: "陪我坐一会",
            urgentContactSignals: "叫不醒时打电话",
            groundingSteps: "",
            safetySentence: ""
        )
        let cards = SafetyCardOrganizer.migrate(from: plan, existingCards: [])
        XCTAssertEqual(cards.count, 2)
        XCTAssertTrue(cards.contains { $0.content == "陪我坐一会" && $0.triggerTags == ["焦虑发作"] })
        XCTAssertTrue(cards.contains { $0.content == "叫不醒时打电话" && $0.triggerTags == ["紧急求助"] })
        // sortOrder 连续从 0 开始，保证迁移后顺序稳定。
        XCTAssertEqual(Set(cards.map(\.sortOrder)), [0, 1])
    }

    func testMigratedCardsPassSafetyTextPolicy() {
        let plan = SafetyPlanDTO(neededHelpDuringAnxiety: "陪我坐一会")
        let cards = SafetyCardOrganizer.migrate(from: plan, existingCards: [])
        for card in cards {
            XCTAssertTrue(SafetyTextPolicy.isAllowed(card.title), "标题含禁词: \(card.title)")
        }
    }
}
