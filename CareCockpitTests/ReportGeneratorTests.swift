import XCTest
@testable import CareCockpit

final class ReportGeneratorTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    func testEmptyDataGeneratesReport() {
        let markdown = ReportGenerator.generateMarkdown(
            episodes: [],
            medications: [],
            checkIns: [],
            frictions: [],
            range: .last7,
            now: now
        )

        XCTAssertTrue(markdown.contains("# Care Cockpit 复查摘要"))
        XCTAssertTrue(markdown.contains("- 发作记录次数：0 次"))
        XCTAssertTrue(markdown.contains("- 用药记录次数：0 次"))
        XCTAssertTrue(markdown.contains("以上内容来自个人记录"))
    }

    func testAnxietyEpisodeStatsAreCorrect() {
        let episodes = [
            AnxietyEpisode(startTime: now, intensity: 4, symptoms: ["心慌"], triggers: ["学习"]),
            AnxietyEpisode(startTime: now.addingTimeInterval(-3_600), intensity: 8, symptoms: ["胸闷"], triggers: ["学习"])
        ]

        let markdown = ReportGenerator.generateMarkdown(
            episodes: episodes,
            medications: [],
            checkIns: [],
            frictions: [],
            range: .last7,
            now: now
        )

        XCTAssertTrue(markdown.contains("- 发作记录次数：2 次"))
        XCTAssertTrue(markdown.contains("- 最高焦虑强度：8/10"))
        XCTAssertTrue(markdown.contains("学习（2 次）"))
    }

    func testMedicationCountIsCorrect() {
        let medications = [
            MedicationLog(time: now, medicineName: "按医嘱药物", doseText: "按医嘱", sideEffects: ["困倦"]),
            MedicationLog(time: now.addingTimeInterval(-7_200), medicineName: "按医嘱药物", doseText: "按医嘱")
        ]

        let markdown = ReportGenerator.generateMarkdown(
            episodes: [],
            medications: medications,
            checkIns: [],
            frictions: [],
            range: .last7,
            now: now
        )

        XCTAssertTrue(markdown.contains("- 用药记录次数：2 次"))
        XCTAssertTrue(markdown.contains("- 药后困倦/乏力相关记录次数：1 次"))
    }

    func testEnhancedSectionsExist() {
        let episodes = [
            AnxietyEpisode(startTime: now, intensity: 8, symptoms: ["心慌"], triggers: ["学习"])
        ]
        let medications = [
            MedicationLog(time: now, medicineName: "按医嘱药物", doseText: "按医嘱", sideEffects: ["乏力"])
        ]
        let frictions = [
            StudyFrictionLog(time: now, subject: "数学", plannedTask: "错题整理", frictionTypes: ["任务太大"], minimumNextStep: "只打开书")
        ]

        let markdown = ReportGenerator.generateMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: [],
            frictions: frictions,
            range: .last7,
            now: now
        )

        XCTAssertTrue(markdown.contains("## 近期状态变化"))
        XCTAssertTrue(markdown.contains("## 复查时可向医生反馈的问题"))
        XCTAssertTrue(markdown.contains("## 原始记录摘要"))
        XCTAssertTrue(markdown.contains("可向医生确认"))
        XCTAssertTrue(markdown.contains("最近 3 条焦虑发作"))
    }

    func testReportRecordCountsRemainCorrectWithMixedData() {
        let markdown = ReportGenerator.generateMarkdown(
            episodes: [AnxietyEpisode(startTime: now, intensity: 7)],
            medications: [MedicationLog(time: now, medicineName: "按医嘱药物", doseText: "按医嘱")],
            checkIns: [DailyCheckIn(date: now, anxietyScore: 5)],
            frictions: [StudyFrictionLog(time: now, plannedTask: "数学一小节", frictionTypes: ["任务太大"])],
            range: .last7,
            now: now
        )

        XCTAssertTrue(markdown.contains("- 发作记录次数：1 次"))
        XCTAssertTrue(markdown.contains("- 用药记录次数：1 次"))
        XCTAssertTrue(markdown.contains("- 高频启动摩擦 Top 3：任务太大（1 次）"))
    }

    func testTopThreeCountsAndSortsByFrequency() {
        let result = ReportGenerator.topThree(["学习", "家庭", "学习", "睡眠不足", "家庭", "家庭", ""])

        XCTAssertEqual(result.count, 3)
        XCTAssertEqual(result[0].0, "家庭")
        XCTAssertEqual(result[0].1, 3)
        XCTAssertEqual(result[1].0, "学习")
        XCTAssertEqual(result[1].1, 2)
    }
}
