import XCTest
@testable import CareCockpit

// C1 AD4 导出管线重构测试：验证新临床结构存在、脱敏档位映射、受众纳入裁剪，且不破坏旧结构。
final class ReportPipelineTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    private func makeData(
        episodes: [AnxietyEpisode] = [],
        medications: [MedicationLog] = [],
        checkIns: [DailyCheckIn] = [],
        frictions: [StudyFrictionLog] = [],
        sleepSessions: [SleepSession] = []
    ) -> ReportData {
        ReportDataSelector.select(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: .last7,
            now: now,
            calendar: .current
        )
    }

    // MARK: - 新临床结构 section 存在（增强）

    func testNewClinicalSectionsAppear() {
        let markdown = ReportGenerator.generateDoctorVisitPacketMarkdown(
            episodes: [AnxietyEpisode(startTime: now, intensity: 8, symptoms: ["心慌"], triggers: ["学习"])],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片")],
            checkIns: [],
            frictions: [],
            range: .last7,
            now: now
        )

        // 新增：主诉摘要 + 复查时间线
        XCTAssertTrue(markdown.contains("## 主诉摘要"))
        XCTAssertTrue(markdown.contains("## 复查时间线"))
        // 旧结构仍在
        ["## 数据范围", "## 状态概览", "## 睡眠与恢复", "## 趋势摘要", "## 用药记录", "## 焦虑发作时间线", "## 学习启动摩擦摘要", "## 复查问题清单", "## 安全声明"].forEach {
            XCTAssertTrue(markdown.contains($0), "缺少 section: \($0)")
        }
    }

    func testReportStartsWithTitle() {
        let markdown = ReportGenerator.generateMarkdown(
            episodes: [], medications: [], checkIns: [], frictions: [],
            range: .last7, now: now
        )
        XCTAssertTrue(markdown.hasPrefix("# Care Cockpit 复查包"))
    }

    func testPipelineNoForbiddenPhrases() {
        let markdown = ReportGenerator.generateDoctorVisitPacketMarkdown(
            episodes: [AnxietyEpisode(startTime: now, intensity: 9, triggers: ["学习"])],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片", sideEffects: ["乏力"])],
            checkIns: [DailyCheckIn(date: now, anxietyScore: 8)],
            frictions: [],
            sleepSessions: [SleepSession(startTime: now.addingTimeInterval(-3_600), endTime: now, afterWakeState: ["头昏"])],
            range: .last7,
            now: now
        )
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: markdown), [])
    }

    // MARK: - C4 脱敏档位映射

    func testRedactionLevelMapping() {
        XCTAssertFalse(ReportRedactionMapping.options(for: .minimal).isRedacted)

        let standard = ReportRedactionMapping.options(for: .standard)
        XCTAssertTrue(standard.hidesDetailedNotes)
        XCTAssertTrue(standard.hidesExactTime)
        XCTAssertFalse(standard.hidesMedicineName)

        let strict = ReportRedactionMapping.options(for: .strict)
        XCTAssertTrue(strict.hidesMedicineName)
        XCTAssertTrue(strict.hidesDose)
        XCTAssertTrue(strict.hidesDetailedNotes)
        XCTAssertTrue(strict.hidesEmergencyPhone)
        XCTAssertTrue(strict.hidesExactTime)
    }

    func testStrictProfileHidesMedicineAndDose() {
        let profile = ExportProfile(audience: .myself, redactionLevel: .strict)
        let markdown = ReportGenerator.generate(
            profile: profile,
            episodes: [],
            medications: [MedicationLog(time: now, medicineName: "氯硝西泮", doseText: "1片", note: "私密备注")],
            checkIns: [],
            frictions: [],
            range: .last7,
            now: now
        )
        XCTAssertFalse(markdown.contains("氯硝西泮"))
        XCTAssertFalse(markdown.contains("私密备注"))
        XCTAssertTrue(markdown.contains("药物记录"))
    }

    func testMinimalDoctorProfileKeepsFullInfo() {
        let profile = ExportProfile(audience: .doctor, redactionLevel: .minimal)
        let markdown = ReportGenerator.generate(
            profile: profile,
            episodes: [],
            medications: [MedicationLog(time: now, medicineName: "氯硝西泮", doseText: "1片", note: "私密备注")],
            checkIns: [],
            frictions: [],
            range: .last7,
            now: now
        )
        XCTAssertTrue(markdown.contains("氯硝西泮"))
        XCTAssertTrue(markdown.contains("私密备注"))
    }

    // MARK: - C4 受众纳入数据类型裁剪

    func testFamilyAudienceExcludesFrictionSection() {
        let profile = ExportProfile(audience: .family, redactionLevel: .standard)
        let markdown = ReportGenerator.generate(
            profile: profile,
            episodes: [],
            medications: [],
            checkIns: [],
            frictions: [StudyFrictionLog(time: now, subject: "数学", plannedTask: "错题", frictionTypes: ["任务太大"])],
            range: .last7,
            now: now
        )
        // 家长默认不含学习启动摩擦明细 section
        XCTAssertFalse(markdown.contains("## 学习启动摩擦摘要"))
        // 但仍含焦虑/用药/睡眠相关 + 安全声明
        XCTAssertTrue(markdown.contains("## 安全声明"))
    }

    func testDoctorAudienceIncludesAllSections() {
        let profile = ExportProfile(audience: .doctor, redactionLevel: .minimal)
        let markdown = ReportGenerator.generate(
            profile: profile,
            episodes: [],
            medications: [],
            checkIns: [],
            frictions: [StudyFrictionLog(time: now, plannedTask: "错题", frictionTypes: ["任务太大"])],
            range: .last7,
            now: now
        )
        XCTAssertTrue(markdown.contains("## 学习启动摩擦摘要"))
    }

    func testExplicitIncludedTypesOverrideAudienceDefault() {
        // 家长 + 显式只要 anxiety：应不含用药/睡眠 section。
        let profile = ExportProfile(audience: .family, redactionLevel: .standard, includedDataTypes: ["anxiety"])
        let markdown = ReportGenerator.generate(
            profile: profile,
            episodes: [AnxietyEpisode(startTime: now, intensity: 6)],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片")],
            checkIns: [],
            frictions: [],
            sleepSessions: [SleepSession(startTime: now.addingTimeInterval(-3_600), endTime: now)],
            range: .last7,
            now: now
        )
        XCTAssertTrue(markdown.contains("## 焦虑发作时间线"))
        XCTAssertFalse(markdown.contains("## 用药记录"))
        XCTAssertFalse(markdown.contains("## 睡眠与恢复"))
    }

    // MARK: - select 阶段统计正确

    func testSelectorAggregatesCounts() {
        let data = makeData(
            episodes: [
                AnxietyEpisode(startTime: now, intensity: 4),
                AnxietyEpisode(startTime: now.addingTimeInterval(-3_600), intensity: 8)
            ],
            medications: [MedicationLog(time: now, medicineName: "药物A", doseText: "1片", sideEffects: ["困倦"])]
        )
        XCTAssertEqual(data.episodeCount, 2)
        XCTAssertEqual(data.maxIntensity, 8)
        XCTAssertEqual(data.medicationCount, 1)
        XCTAssertEqual(data.fatigueRelatedCount, 1)
    }
}
