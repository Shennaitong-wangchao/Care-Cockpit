import XCTest
@testable import CareCockpit

// InsightFeed 测试（B2/B3/B5/B7 共用的渲染层）：
// ① 渲染输出文案与模板一致、占位被替换；
// ② 共现/基线卡带「和医生聊聊」出口，描述类不带（R7）；
// ③ 所有渲染输出过 R6 禁词扫描（合规生死线）；
// ④ 模板缺失的卡被丢弃，不出现半渲染文本。
final class InsightFeedTests: XCTestCase {
    private let zone = TimeZone(identifier: "UTC")!
    private var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = zone
        return c
    }
    private let today = LocalDate(year: 2026, month: 4, day: 15)

    private func dayDate(offset: Int, hour: Int = 12) -> Date {
        let base = today.adding(days: offset, calendar: calendar).startOfDay(in: calendar)
        return calendar.date(byAdding: .hour, value: hour, to: base) ?? base
    }
    private func episode(offset: Int) -> AnxietyEpisode {
        AnxietyEpisode(startTime: dayDate(offset: offset, hour: 9), intensity: 6)
    }
    private func sleep(offset: Int, minutes: Int) -> SleepSession {
        let start = dayDate(offset: offset, hour: 1)
        let end = calendar.date(byAdding: .minute, value: minutes, to: start) ?? start
        return SleepSession(startTime: start, endTime: end)
    }

    // R6 禁词表（与 INSIGHT_TEMPLATES.md §禁词 一致）。命中任一即合规失败。
    private let forbiddenWords = [
        "因为", "所以", "导致", "引发", "会引起", "造成", "使得", "因此",
        "说明你", "意味着你", "表明你", "证明",
        "because", "therefore", "causes", "leads to", "results in", "due to", "proves that", "means you"
    ]

    // MARK: - 渲染正确性

    // 周览卡无条件生成（窗内有记录），文案含替换后的数字、不含 raw 占位。
    func testWeeklySummaryRendered() {
        let cards = InsightFeed.render(
            episodes: [episode(offset: 0), episode(offset: -1)],
            sleeps: [sleep(offset: 0, minutes: 420)],
            today: today, zone: zone
        )
        let summary = cards.first { $0.templateId == "descriptive.weekly_summary" }
        XCTAssertNotNil(summary)
        XCTAssertTrue(summary!.text.contains("发作 2 次"))
        XCTAssertFalse(summary!.text.contains("{")) // 占位已全部替换
        XCTAssertFalse(summary!.showsDoctorExit) // 描述类不带转介出口
    }

    // 共现卡命中 → 带「和医生聊聊」出口（R7）。
    func testCooccurrenceShowsDoctorExit() {
        let sleeps = [
            sleep(offset: -8, minutes: 480), sleep(offset: -10, minutes: 480),
            sleep(offset: -12, minutes: 480), sleep(offset: -14, minutes: 480),
            sleep(offset: -2, minutes: 300), sleep(offset: -4, minutes: 300),
            sleep(offset: -6, minutes: 300)
        ]
        let episodes = [episode(offset: -2), episode(offset: -4), episode(offset: -6)]
        let cards = InsightFeed.render(episodes: episodes, sleeps: sleeps, today: today, zone: zone)

        let cooc = cards.first { $0.templateId == "cooccurrence.sleep_anxiety" }
        XCTAssertNotNil(cooc)
        XCTAssertTrue(cooc!.showsDoctorExit)
        XCTAssertTrue(cooc!.text.contains("3 次"))
    }

    // 基线 busier 卡也带转介出口。
    func testBaselineShowsDoctorExit() {
        let weekEpisodes = [episode(offset: 0), episode(offset: -2), episode(offset: -4), episode(offset: -6)]
        let earlier = [-8, -10, -12, -14, -16, -18].map { episode(offset: $0) }
        let cards = InsightFeed.render(episodes: weekEpisodes + earlier, today: today, zone: zone)

        let base = cards.first { $0.category == .baseline }
        XCTAssertNotNil(base)
        XCTAssertTrue(base!.showsDoctorExit)
    }

    // MARK: - R6 禁词扫描（合规生死线）

    // 对一组会触发各类卡的输入跑渲染，扫描所有输出文案不含任何硬因果词。
    func testRenderedTextContainsNoForbiddenWords() {
        let sleeps = [
            sleep(offset: -8, minutes: 480), sleep(offset: -10, minutes: 480),
            sleep(offset: -12, minutes: 480), sleep(offset: -14, minutes: 480),
            sleep(offset: -2, minutes: 300), sleep(offset: -4, minutes: 300),
            sleep(offset: -6, minutes: 300), sleep(offset: 0, minutes: 420)
        ]
        let episodes = [episode(offset: -2), episode(offset: -4), episode(offset: -6), episode(offset: 0)]
        let cards = InsightFeed.render(episodes: episodes, sleeps: sleeps, today: today, zone: zone)

        XCTAssertFalse(cards.isEmpty)
        for card in cards {
            for word in forbiddenWords {
                XCTAssertFalse(card.text.contains(word), "渲染文案命中禁词「\(word)」: \(card.text)")
            }
        }
    }

    // 扫描所有模板的 zh 文案本身也不含禁词（防止改模板时引入因果词）。
    func testAllTemplateTextContainsNoForbiddenWords() {
        for (id, template) in InsightTemplates.all {
            for word in forbiddenWords {
                XCTAssertFalse(template.zh.contains(word), "模板 \(id) zh 命中禁词「\(word)」")
                if let en = template.en {
                    XCTAssertFalse(en.lowercased().contains(word.lowercased()), "模板 \(id) en 命中禁词「\(word)」")
                }
            }
        }
    }

    // MARK: - 降级

    // 无记录 → 空 feed（不硬凑）。
    func testEmptyInputYieldsNoCards() {
        let cards = InsightFeed.render(today: today, zone: zone)
        XCTAssertTrue(cards.isEmpty)
    }
}
