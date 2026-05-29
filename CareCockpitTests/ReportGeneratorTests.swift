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

        XCTAssertTrue(markdown.contains("# Care Cockpit 复查包"))
        XCTAssertTrue(markdown.contains("- 焦虑发作次数：0 次"))
        XCTAssertTrue(markdown.contains("- 用药次数：0 次"))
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

        XCTAssertTrue(markdown.contains("- 焦虑发作次数：2 次"))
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

        XCTAssertTrue(markdown.contains("- 用药次数：2 次"))
        XCTAssertTrue(markdown.contains("- 药后困倦/乏力记录次数：1 次"))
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

        XCTAssertTrue(markdown.contains("## 趋势摘要"))
        XCTAssertTrue(markdown.contains("## 复查问题清单"))
        XCTAssertTrue(markdown.contains("## 焦虑发作时间线"))
        XCTAssertTrue(markdown.contains("可以问问医生"))
        XCTAssertTrue(markdown.contains("启动困难是状态信号"))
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

        XCTAssertTrue(markdown.contains("- 焦虑发作次数：1 次"))
        XCTAssertTrue(markdown.contains("- 用药次数：1 次"))
        XCTAssertTrue(markdown.contains("- 高频启动摩擦 Top 5：任务太大（1 次）"))
    }

    func testReportContainsSleepRecoverySection() {
        let markdown = ReportGenerator.generateMarkdown(
            episodes: [],
            medications: [],
            checkIns: [],
            frictions: [],
            sleepSessions: [
                SleepSession(
                    startTime: now.addingTimeInterval(-3_600),
                    endTime: now,
                    sleepType: "药后睡眠",
                    sleepQuality: 6,
                    wakeEnergy: 4,
                    preSleepState: ["药后困"],
                    afterWakeState: ["仍然困"],
                    relatedMedication: true
                )
            ],
            range: .last7,
            now: now
        )

        XCTAssertTrue(markdown.contains("## 睡眠与恢复"))
        XCTAssertTrue(markdown.contains("- 睡眠记录数量：1 条"))
        XCTAssertTrue(markdown.contains("- 药后睡眠次数：1 次"))
        XCTAssertTrue(markdown.contains("醒来还觉得困或头昏的情况出现了 1 次"))
    }

    func testSleepSummaryDoesNotContainForbiddenMedicalPhrases() {
        let markdown = ReportGenerator.generateMarkdown(
            episodes: [],
            medications: [],
            checkIns: [],
            frictions: [],
            sleepSessions: [
                SleepSession(
                    startTime: now.addingTimeInterval(-3_600),
                    endTime: now,
                    sleepType: "焦虑后恢复",
                    afterWakeState: ["头昏"],
                    relatedAnxiety: true
                )
            ],
            range: .last7,
            now: now
        )

        ["睡眠障碍", "建议服药", "病情加重", "病情好转", "建议停药", "应该调整药物"].forEach {
            XCTAssertFalse(markdown.contains($0))
        }
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: markdown), [])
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
