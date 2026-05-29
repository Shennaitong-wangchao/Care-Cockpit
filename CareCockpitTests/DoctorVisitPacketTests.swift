import XCTest
@testable import CareCockpit

final class DoctorVisitPacketTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    func testEmptyDataGeneratesDoctorVisitPacket() {
        let markdown = packet()

        XCTAssertTrue(markdown.contains("# Care Cockpit 复查包"))
        XCTAssertTrue(markdown.contains("## 数据范围"))
        XCTAssertTrue(markdown.contains("## 安全声明"))
        XCTAssertTrue(markdown.contains("- 焦虑发作次数：0 次"))
    }

    func testPacketContainsAllRequiredSectionsWithData() {
        let markdown = packet(
            episodes: [AnxietyEpisode(startTime: now, intensity: 8, symptoms: ["心慌"], triggers: ["学习"])],
            medications: [MedicationLog(time: now, medicineName: "按医嘱药物", doseText: "按医嘱", sideEffects: ["困倦"])],
            checkIns: [DailyCheckIn(date: now, energyScore: 4, sleepHours: 6.5, startupDifficulty: 7)],
            frictions: [StudyFrictionLog(time: now, plannedTask: "数学", frictionTypes: ["任务太大"], minimumNextStep: "只打开书")]
        )

        ["## 状态概览", "## 睡眠与恢复", "## 趋势摘要", "## 用药沟通表", "## 焦虑发作时间线", "## 学习启动摩擦摘要", "## 复查问题清单", "## 安全声明"].forEach {
            XCTAssertTrue(markdown.contains($0))
        }
    }

    func testMedicalBoundaryCopyExists() {
        let markdown = packet(medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片")])

        XCTAssertTrue(markdown.contains("不提供诊断、处方或用药调整建议"))
        XCTAssertTrue(markdown.contains("用药方案请以医生判断为准"))
        XCTAssertTrue(markdown.contains("不代表用药建议"))
    }

    func testPacketDoesNotContainForbiddenMedicalPhrases() {
        let markdown = packet(
            episodes: [AnxietyEpisode(startTime: now, intensity: 9, triggers: ["学习"])],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片", sideEffects: ["乏力"])],
            checkIns: [DailyCheckIn(date: now, anxietyScore: 8)]
        )

        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: markdown), [])
    }

    func testRecordCountsAreCorrect() {
        let markdown = packet(
            episodes: [
                AnxietyEpisode(startTime: now, intensity: 4),
                AnxietyEpisode(startTime: now.addingTimeInterval(-3_600), intensity: 8)
            ],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "按医嘱")],
            checkIns: [DailyCheckIn(date: now)],
            frictions: [StudyFrictionLog(time: now, plannedTask: "整理错题")]
        )

        XCTAssertTrue(markdown.contains("今日状态 1 条，焦虑/惊恐发作 2 条，用药 1 条，学习启动摩擦 1 条，睡眠记录 0 条"))
        XCTAssertTrue(markdown.contains("- 焦虑发作次数：2 次"))
        XCTAssertTrue(markdown.contains("- 用药次数：1 次"))
    }

    func testPacketSleepQuestionsUseConfirmWithDoctorLanguage() {
        let markdown = packet(
            sleepSessions: [SleepSession(startTime: now.addingTimeInterval(-3_600), endTime: now, sleepType: "白天补觉")]
        )

        XCTAssertTrue(markdown.contains("白天困倦和用药时间是否需要向医生确认"))
        XCTAssertTrue(markdown.contains("可向医生确认"))
    }

    func testMedicationTableContainsCommunicationFields() {
        let markdown = packet(
            medications: [
                MedicationLog(time: now, medicineName: "药物A", doseText: "1片", reason: "医生安排", sedationLevel: 5, sedationDurationHours: 2, sideEffects: ["困倦"], note: "饭后")
            ]
        )

        XCTAssertTrue(markdown.contains("| 时间 | 药名 | 剂量文本 | 原因 | 镇静程度 | 镇静持续时间 | 副作用 | 备注 |"))
        XCTAssertTrue(markdown.contains("药物A"))
        XCTAssertTrue(markdown.contains("1片"))
        XCTAssertTrue(markdown.contains("困倦"))
    }

    func testRedactedPacketHidesMedicineDoseNotesAndExactTime() {
        let markdown = packet(
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片", note: "详细备注")],
            redactionOptions: ExportRedactionOptions(
                hidesMedicineName: true,
                hidesDose: true,
                hidesDetailedNotes: true,
                hidesExactTime: true
            )
        )

        XCTAssertFalse(markdown.contains("药物A"))
        XCTAssertFalse(markdown.contains("1片"))
        XCTAssertFalse(markdown.contains("详细备注"))
        XCTAssertTrue(markdown.contains("药物记录"))
        XCTAssertTrue(markdown.contains("已隐藏"))
    }

    func testNonRedactedPacketKeepsMedicineDoseAndNotes() {
        let markdown = packet(
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片", note: "详细备注")]
        )

        XCTAssertTrue(markdown.contains("药物A"))
        XCTAssertTrue(markdown.contains("1片"))
        XCTAssertTrue(markdown.contains("详细备注"))
    }

    private func packet(
        episodes: [AnxietyEpisode] = [],
        medications: [MedicationLog] = [],
        checkIns: [DailyCheckIn] = [],
        frictions: [StudyFrictionLog] = [],
        sleepSessions: [SleepSession] = [],
        redactionOptions: ExportRedactionOptions = .none
    ) -> String {
        ReportGenerator.generateMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: .last7,
            now: now,
            redactionOptions: redactionOptions
        )
    }
}
