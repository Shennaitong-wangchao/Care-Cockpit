import XCTest
@testable import CareCockpit

// C2/C3/C5/C7 复查工具逻辑测试。
final class ReviewToolsTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    private func makeData(
        episodes: [AnxietyEpisode] = [],
        medications: [MedicationLog] = [],
        checkIns: [DailyCheckIn] = [],
        frictions: [StudyFrictionLog] = [],
        sleepSessions: [SleepSession] = [],
        range: DateRange = .last7
    ) -> ReportData {
        ReportDataSelector.select(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: range,
            now: now,
            calendar: .current
        )
    }

    // MARK: - C5 复查时间线

    func testTimelineMergesEpisodesDoseChangesAndVisit() {
        let item = MedicationItem(name: "药物A")
        let change = DoseChange(dose: "0.5片", changedAt: now.addingTimeInterval(-7_200), item: item)
        let data = makeData(episodes: [AnxietyEpisode(startTime: now.addingTimeInterval(-3_600), intensity: 7, symptoms: ["心慌"])])

        let events = ReviewTimelineBuilder.build(
            data: data,
            doseChanges: [change],
            doctorVisitDate: now.addingTimeInterval(86_400),
            redactionOptions: .none
        )

        // 含三类事件
        XCTAssertTrue(events.contains { $0.kind == .doseChange })
        XCTAssertTrue(events.contains { $0.kind == .episode })
        XCTAssertTrue(events.contains { $0.kind == .doctorVisit })
        // 时间倒序：复查节点（未来）在最前
        XCTAssertEqual(events.first?.kind, .doctorVisit)
    }

    func testTimelineRedactsMedicineAndDoseWhenStrict() {
        let item = MedicationItem(name: "氯硝西泮")
        let change = DoseChange(dose: "1片", changedAt: now.addingTimeInterval(-3_600), item: item)
        let data = makeData()

        let events = ReviewTimelineBuilder.build(
            data: data,
            doseChanges: [change],
            doctorVisitDate: nil,
            redactionOptions: ExportRedactionOptions(hidesMedicineName: true, hidesDose: true)
        )
        let line = events.first { $0.kind == .doseChange }?.line ?? ""
        XCTAssertFalse(line.contains("氯硝西泮"))
        XCTAssertFalse(line.contains("1片"))
    }

    func testTimelineExcludesOutOfRangeDoseChanges() {
        let item = MedicationItem(name: "药物A")
        // 60 天前，超出 last7 范围
        let old = DoseChange(dose: "1片", changedAt: now.addingTimeInterval(-60 * 86_400), item: item)
        let data = makeData()
        let events = ReviewTimelineBuilder.build(data: data, doseChanges: [old], doctorVisitDate: nil, redactionOptions: .none)
        XCTAssertFalse(events.contains { $0.kind == .doseChange })
    }

    // MARK: - C3 问诊清单

    func testQuestionListIsTemplateBasedAndCompliant() {
        let data = makeData(
            episodes: [AnxietyEpisode(startTime: now, intensity: 8, triggers: ["学习"])],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片", sideEffects: ["困倦"])]
        )
        let items = QuestionListGenerator.generate(for: data)
        XCTAssertFalse(items.isEmpty)
        // 全部问题过禁词扫描
        items.forEach {
            XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: $0.text), [], "问题含禁词: \($0.text)")
        }
        // 来源说明带上区间
        XCTAssertTrue(items.allSatisfy { $0.sourceReference.contains("最近 7 天") })
    }

    func testQuestionListExportOnlyChecked() {
        let data = makeData(episodes: [AnxietyEpisode(startTime: now, intensity: 5)])
        var items = QuestionListGenerator.generate(for: data)
        XCTAssertTrue(QuestionListGenerator.exportChecked(items).isEmpty)

        items[0].isChecked = true
        let text = QuestionListGenerator.exportChecked(items)
        XCTAssertTrue(text.contains("## 我想问医生的问题"))
        XCTAssertTrue(text.contains(items[0].text))
    }

    // MARK: - C2 临床可视化

    func testClinicalHeatmapAlignsToRangeDays() {
        let data = ClinicalVisualizationBuilder.build(
            episodes: [AnxietyEpisode(startTime: now, intensity: 6)],
            checkIns: [DailyCheckIn(date: now, anxietyScore: 6)],
            medications: [],
            frictions: [],
            sleepSessions: [],
            doseChanges: [],
            range: .last7,
            now: now
        )
        // 热力格子数量等于 range 天数
        XCTAssertEqual(data.heatCells.count, 7)
    }

    func testClinicalDoseTimelineParsesNumericDose() {
        let item = MedicationItem(name: "药物A")
        let change = DoseChange(dose: "0.5片", changedAt: now.addingTimeInterval(-3_600), item: item)
        let data = ClinicalVisualizationBuilder.build(
            episodes: [],
            checkIns: [],
            medications: [],
            frictions: [],
            sleepSessions: [],
            doseChanges: [change],
            range: .last7,
            now: now
        )
        XCTAssertEqual(data.doseTimeline.count, 1)
        XCTAssertEqual(data.doseTimeline.first?.doseValue, 0.5)
    }

    // MARK: - C7 复查前准备

    func testPrepChecklistAddsReminderItemWhenNoReminder() {
        let data = makeData(medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片")])
        let items = ReviewPrepChecklist.items(for: data, hasDoctorVisitReminder: false)
        XCTAssertTrue(items.contains { $0.id == "prep-reminder" })
        // 有用药 → 含用药整理项
        XCTAssertTrue(items.contains { $0.id == "prep-dose" })
    }

    func testPrepChecklistOmitsReminderItemWhenReminderSet() {
        let data = makeData()
        let items = ReviewPrepChecklist.items(for: data, hasDoctorVisitReminder: true)
        XCTAssertFalse(items.contains { $0.id == "prep-reminder" })
    }
}
