import XCTest
@testable import CareCockpit

// InsightEngine 测试：① 各规则命中/不命中边界；② 禁词扫描所有模板渲染输出；
// ③ 读 records_sample.json 跑引擎并对拍 insight_expected.json。
// 引擎是纯函数，所有用例用固定 today + UTC 时区构造确定性输入。
final class InsightEngineTests: XCTestCase {
    private let zone = TimeZone(identifier: "UTC")!
    private var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = zone
        return c
    }
    // 合成用例统一锚定的「今天」。具体日期不影响逻辑（全用相对偏移）。
    private let today = LocalDate(year: 2026, month: 4, day: 15)

    // MARK: - 构造辅助

    // 相对 today 偏移若干天、指定小时的 UTC 时刻（offset 负数表示更早）。
    private func dayDate(offset: Int, hour: Int = 12) -> Date {
        let base = today.adding(days: offset, calendar: calendar).startOfDay(in: calendar)
        return calendar.date(byAdding: .hour, value: hour, to: base) ?? base
    }

    private func episode(offset: Int) -> AnxietyEpisode {
        AnxietyEpisode(startTime: dayDate(offset: offset, hour: 9), intensity: 6)
    }

    private func medication(offset: Int) -> MedicationLog {
        MedicationLog(time: dayDate(offset: offset, hour: 10), medicineName: "按医嘱药物")
    }

    private func checkIn(offset: Int) -> DailyCheckIn {
        DailyCheckIn(date: dayDate(offset: offset, hour: 21))
    }

    // 当天内（不跨午夜）的一段睡眠，归属日 = 该偏移日，有效时长 = minutes。
    private func sleep(offset: Int, minutes: Int) -> SleepSession {
        let start = dayDate(offset: offset, hour: 1)
        let end = calendar.date(byAdding: .minute, value: minutes, to: start) ?? start
        return SleepSession(startTime: start, endTime: end)
    }

    private func makeInput(
        checkIns: [DailyCheckIn] = [],
        episodes: [AnxietyEpisode] = [],
        medications: [MedicationLog] = [],
        sleeps: [SleepSession] = [],
        frictions: [StudyFrictionLog] = []
    ) -> InsightInput {
        InsightInput(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            sleeps: sleeps,
            frictions: frictions,
            today: today,
            zone: zone
        )
    }

    private func card(_ cards: [InsightCard], templateId: String) -> InsightCard? {
        cards.first { $0.templateId == templateId }
    }

    // MARK: - R-COOC-1 睡眠短 × 焦虑发作 共现

    // 7 个有睡眠数据的日子，3 个短夜各邻接发作 → 命中，nights=3。
    func testCooccurrenceHitsWhenThreeShortNightsHaveAdjacentEpisodes() {
        // 4 个正常夜 480min + 3 个短夜 300min；中位数=480，阈值=408，短夜<408 命中。
        let sleeps = [
            sleep(offset: -8, minutes: 480), sleep(offset: -10, minutes: 480),
            sleep(offset: -12, minutes: 480), sleep(offset: -14, minutes: 480),
            sleep(offset: -2, minutes: 300), sleep(offset: -4, minutes: 300),
            sleep(offset: -6, minutes: 300)
        ]
        // 每个短夜当天有发作（±1 天内）。
        let episodes = [episode(offset: -2), episode(offset: -4), episode(offset: -6)]
        let cards = InsightEngine.generate(makeInput(episodes: episodes, sleeps: sleeps))

        let cooc = card(cards, templateId: "cooccurrence.sleep_anxiety")
        XCTAssertNotNil(cooc)
        XCTAssertEqual(cooc?.params["nights"], "3")
        XCTAssertEqual(cooc?.category, .cooccurrence)
        XCTAssertEqual(cooc?.involvedTypes, ["sleep", "anxiety"])
    }

    // 只有 2 个短夜邻接发作（第 3 个短夜无邻接发作）→ 不命中。
    func testCooccurrenceNotHitWhenFewerThanThreeAdjacencies() {
        let sleeps = [
            sleep(offset: -8, minutes: 480), sleep(offset: -10, minutes: 480),
            sleep(offset: -12, minutes: 480), sleep(offset: -14, minutes: 480),
            sleep(offset: -2, minutes: 300), sleep(offset: -4, minutes: 300),
            sleep(offset: -6, minutes: 300)
        ]
        // 仅 2 个短夜有邻接发作。
        let episodes = [episode(offset: -2), episode(offset: -4)]
        let cards = InsightEngine.generate(makeInput(episodes: episodes, sleeps: sleeps))
        XCTAssertNil(card(cards, templateId: "cooccurrence.sleep_anxiety"))
    }

    // 有睡眠数据的日子 < 7 → 不出卡（数据不足降级）。
    func testCooccurrenceNotHitWhenTooFewSleepDays() {
        let sleeps = [
            sleep(offset: -2, minutes: 300), sleep(offset: -4, minutes: 300),
            sleep(offset: -6, minutes: 300), sleep(offset: -8, minutes: 480),
            sleep(offset: -10, minutes: 480), sleep(offset: -12, minutes: 480)
        ] // 仅 6 天
        let episodes = [episode(offset: -2), episode(offset: -4), episode(offset: -6)]
        let cards = InsightEngine.generate(makeInput(episodes: episodes, sleeps: sleeps))
        XCTAssertNil(card(cards, templateId: "cooccurrence.sleep_anxiety"))
    }

    // MARK: - R-BASE-1 本周比平时安静/吵

    // 近 7 天发作明显多于周均 → busier_week。
    func testBaselineBusierWeek() {
        // 周内 4 次（offsets 0,-2,-4,-6 共 4 天），更早 6 次（6 个不同日）。
        // base 总 10，avg7 = 10/30*7 ≈ 2.333；c7=4 > 2.333*1.3 ≈ 3.03 → busier。
        let weekEpisodes = [episode(offset: 0), episode(offset: -2), episode(offset: -4), episode(offset: -6)]
        let earlier = [-8, -10, -12, -14, -16, -18].map { episode(offset: $0) }
        let cards = InsightEngine.generate(makeInput(episodes: weekEpisodes + earlier))

        let base = card(cards, templateId: "baseline.busier_week")
        XCTAssertNotNil(base)
        XCTAssertEqual(base?.params["n"], "4")
        XCTAssertEqual(base?.category, .baseline)
        XCTAssertNil(card(cards, templateId: "baseline.calmer_week"))
    }

    // 近 7 天发作明显少于周均 → calmer_week。
    func testBaselineCalmerWeek() {
        // 周内 2 次（offsets 0,-3），更早 12 次（12 个不同日）。
        // base 总 14，avg7 = 14/30*7 ≈ 3.267；c7=2 < 3.267*0.7 ≈ 2.287 → calmer。
        let weekEpisodes = [episode(offset: 0), episode(offset: -3)]
        let earlier = Array(8...19).map { episode(offset: -$0) }
        let cards = InsightEngine.generate(makeInput(episodes: weekEpisodes + earlier))

        let base = card(cards, templateId: "baseline.calmer_week")
        XCTAssertNotNil(base)
        XCTAssertEqual(base?.params["n"], "2")
        XCTAssertNil(card(cards, templateId: "baseline.busier_week"))
    }

    // c7 落在常态区间 [0.7*avg7, 1.3*avg7] → 不出基线卡（不打扰）。
    func testBaselineNormalBandEmitsNoCard() {
        // 周内 3 次（offsets 0,-2,-4），更早 10 次。base 总 13，avg7 ≈ 3.033。
        // 常态带 [2.123, 3.943]；c7=3 在带内 → 不出卡。
        let weekEpisodes = [episode(offset: 0), episode(offset: -2), episode(offset: -4)]
        let earlier = Array(8...17).map { episode(offset: -$0) }
        let cards = InsightEngine.generate(makeInput(episodes: weekEpisodes + earlier))

        XCTAssertNil(card(cards, templateId: "baseline.calmer_week"))
        XCTAssertNil(card(cards, templateId: "baseline.busier_week"))
    }

    // 30 天内有记录的天数 < 10 → 数据不足，不出基线卡。
    func testBaselineNotEnoughHistory() {
        // 仅 5 个有记录日（全在周内），不够 10 天基线。
        let episodes = [episode(offset: 0), episode(offset: -1), episode(offset: -2),
                        episode(offset: -3), episode(offset: -4)]
        let cards = InsightEngine.generate(makeInput(episodes: episodes))
        XCTAssertNil(card(cards, templateId: "baseline.calmer_week"))
        XCTAssertNil(card(cards, templateId: "baseline.busier_week"))
    }

    // MARK: - R-DESC-1 本周描述性概览

    // 窗内有记录 → 无条件出卡，统计 n/h/m 与 involvedTypes 正确。
    func testWeeklySummaryCountsAndAverage() {
        // 2 次发作、1 次用药、2 天睡眠（420 + 480 = 900min over 2 days → 7.5h）。
        let episodes = [episode(offset: 0), episode(offset: -1)]
        let medications = [medication(offset: -2)]
        let sleeps = [sleep(offset: 0, minutes: 420), sleep(offset: -1, minutes: 480)]
        let checkIns = [checkIn(offset: -3)]
        let cards = InsightEngine.generate(
            makeInput(checkIns: checkIns, episodes: episodes, medications: medications, sleeps: sleeps)
        )

        let summary = card(cards, templateId: "descriptive.weekly_summary")
        XCTAssertNotNil(summary)
        XCTAssertEqual(summary?.params["n"], "2")
        XCTAssertEqual(summary?.params["m"], "1")
        XCTAssertEqual(summary?.params["h"], "7.5") // 900/2/60 = 7.5
        XCTAssertEqual(summary?.involvedTypes, ["sleep", "anxiety", "medication", "checkin"])
    }

    // 无睡眠数据 → h = "—"。
    func testWeeklySummaryDashHoursWhenNoSleep() {
        let cards = InsightEngine.generate(makeInput(episodes: [episode(offset: -1)]))
        let summary = card(cards, templateId: "descriptive.weekly_summary")
        XCTAssertEqual(summary?.params["h"], "—")
    }

    // 半进位边界：375min/天 = 6.25h → half-up 6.3。
    func testWeeklySummaryHoursHalfUpRounding() {
        let sleeps = [sleep(offset: 0, minutes: 300), sleep(offset: -1, minutes: 450)] // 750/2 = 375min
        let cards = InsightEngine.generate(makeInput(sleeps: sleeps))
        XCTAssertEqual(card(cards, templateId: "descriptive.weekly_summary")?.params["h"], "6.3")
    }

    // 窗内无任何记录 → 不出周览卡（也不出任何卡）。
    func testWeeklySummaryEmptyWhenNoRecordsInWindow() {
        // 记录都在 7 天窗之外。
        let episodes = [episode(offset: -20)]
        let cards = InsightEngine.generate(makeInput(episodes: episodes))
        XCTAssertNil(card(cards, templateId: "descriptive.weekly_summary"))
    }

    // MARK: - R-DESC-2 记录连续性里程碑

    // 恰好连续 7 天有记录 → 出 streak 卡，days=7。
    func testStreakHitsAtMilestone() {
        let checkIns = (0...6).map { checkIn(offset: -$0) } // offsets 0..-6 连续 7 天
        let cards = InsightEngine.generate(makeInput(checkIns: checkIns))
        let streak = card(cards, templateId: "descriptive.streak")
        XCTAssertNotNil(streak)
        XCTAssertEqual(streak?.params["days"], "7")
        XCTAssertEqual(streak?.involvedTypes, [])
    }

    // 连续 8 天（非里程碑值）→ 不出卡（避免天天弹）。
    func testStreakNotHitWhenNotExactMilestone() {
        let checkIns = (0...7).map { checkIn(offset: -$0) } // 连续 8 天
        let cards = InsightEngine.generate(makeInput(checkIns: checkIns))
        XCTAssertNil(card(cards, templateId: "descriptive.streak"))
    }

    // today 当天无记录 → 当前连续为 0，不出卡（哪怕历史上有长连续段）。
    func testStreakBrokenWhenTodayHasNoRecord() {
        let checkIns = (1...7).map { checkIn(offset: -$0) } // offsets -1..-7，today 无记录
        let cards = InsightEngine.generate(makeInput(checkIns: checkIns))
        XCTAssertNil(card(cards, templateId: "descriptive.streak"))
    }

    // MARK: - 排序与去重

    func testCardsSortedByCategoryPriority() {
        // 构造同时命中 cooccurrence + baseline + descriptive 的输入。
        let sleeps = [
            sleep(offset: -8, minutes: 480), sleep(offset: -10, minutes: 480),
            sleep(offset: -12, minutes: 480), sleep(offset: -14, minutes: 480),
            sleep(offset: -2, minutes: 300), sleep(offset: -4, minutes: 300),
            sleep(offset: -6, minutes: 300)
        ]
        let weekEpisodes = [episode(offset: -2), episode(offset: -4), episode(offset: -6), episode(offset: 0)]
        let earlier = [-8, -10, -12, -14, -16, -18].map { episode(offset: $0) }
        let cards = InsightEngine.generate(makeInput(episodes: weekEpisodes + earlier, sleeps: sleeps))

        // 至少含 cooccurrence 与 descriptive；首张必为 cooccurrence（最高优先级）。
        XCTAssertEqual(cards.first?.category, .cooccurrence)
        let priorities = cards.map { $0.category.sortPriority }
        XCTAssertEqual(priorities, priorities.sorted())
    }

    // MARK: - 模板渲染契约

    // 已知模板 + 完整 params → 渲染出文案，且占位被全部替换（无残留 {key}）。
    func testRenderSubstitutesAllPlaceholders() {
        let c = InsightCard(
            templateId: "descriptive.weekly_summary",
            category: .descriptive,
            windowStart: today.adding(days: -6, calendar: calendar),
            windowEnd: today,
            involvedTypes: ["sleep", "anxiety"],
            params: ["n": "2", "h": "7.5", "m": "1"]
        )
        let rendered = InsightTemplates.render(c, language: .zh)
        XCTAssertNotNil(rendered)
        XCTAssertFalse(rendered!.contains("{"), "占位符未被完全替换：\(rendered!)")
        XCTAssertTrue(rendered!.contains("2"))
        XCTAssertTrue(rendered!.contains("7.5"))
    }

    // 未知 templateId → 返回 nil（展示层据此不显示该卡）。
    func testRenderReturnsNilForUnknownTemplate() {
        let c = InsightCard(
            templateId: "nonexistent.template",
            category: .descriptive,
            windowStart: today,
            windowEnd: today,
            involvedTypes: [],
            params: [:]
        )
        XCTAssertNil(InsightTemplates.render(c, language: .zh))
    }

    // MARK: - 禁词扫描（R6，SPEC §7 / 模板表 §禁词）

    // 硬因果禁词表。软措辞（如「如果需要」「是否相关」「可以和医生聊聊」）不在表内，不会误伤。
    private static let forbiddenWords: [String] = [
        "因为", "所以", "导致", "引发", "会引起", "造成", "使得", "因此",
        "说明你", "意味着你", "表明你", "证明",
        "because", "therefore", "causes", "leads to", "results in", "due to", "proves that", "means you"
    ]

    // 用代表性 params 渲染每条模板的 zh 与 en（若有），扫描禁词，命中即 fail。
    func testNoForbiddenWordsInAnyRenderedTemplate() {
        // 为每个 templateId 准备可填满占位的 params。
        let paramsByTemplate: [String: [String: String]] = [
            "cooccurrence.sleep_anxiety": ["nights": "3"],
            "baseline.calmer_week": ["n": "2"],
            "baseline.busier_week": ["n": "5"],
            "descriptive.weekly_summary": ["n": "4", "h": "6.5", "m": "2"],
            "descriptive.streak": ["days": "30"]
        ]
        // 覆盖率自检：模板表的每个键都要有对应 params，避免漏扫。
        XCTAssertEqual(Set(paramsByTemplate.keys), Set(InsightTemplates.all.keys), "禁词扫描遗漏了模板")

        let categoryByTemplate: [String: InsightCategory] = [
            "cooccurrence.sleep_anxiety": .cooccurrence,
            "baseline.calmer_week": .baseline,
            "baseline.busier_week": .baseline,
            "descriptive.weekly_summary": .descriptive,
            "descriptive.streak": .descriptive
        ]

        for (templateId, params) in paramsByTemplate {
            let c = InsightCard(
                templateId: templateId,
                category: categoryByTemplate[templateId] ?? .descriptive,
                windowStart: today,
                windowEnd: today,
                involvedTypes: [],
                params: params
            )
            for language in [InsightTemplates.Language.zh, .en] {
                guard let rendered = InsightTemplates.render(c, language: language) else { continue }
                let lower = rendered.lowercased()
                for word in Self.forbiddenWords {
                    XCTAssertFalse(
                        lower.contains(word.lowercased()),
                        "模板 \(templateId)（\(language.rawValue)）命中禁词「\(word)」：\(rendered)"
                    )
                }
            }
        }
    }

    // 同时也直扫模板表原文（不经渲染），双保险防止禁词藏在非占位文字里。
    func testNoForbiddenWordsInRawTemplateStrings() {
        for (templateId, template) in InsightTemplates.all {
            let texts = [template.zh, template.en].compactMap { $0 }
            for text in texts {
                let lower = text.lowercased()
                for word in Self.forbiddenWords {
                    XCTAssertFalse(
                        lower.contains(word.lowercased()),
                        "模板原文 \(templateId) 命中禁词「\(word)」：\(text)"
                    )
                }
            }
        }
    }

    // MARK: - 对拍测试（R9，SPEC §8）

    // 读 records_sample.json 跑引擎，对 insight_expected.json 逐字段断言。
    // 两端用同一份 fixture 与同一份期望，保证输出一致。
    func testEngineMatchesExpectedFixture() throws {
        let records = try loadRecordsFixture()
        let input = InsightInput(
            checkIns: records.checkIns,
            episodes: records.episodes,
            medications: records.medications,
            sleeps: records.sleeps,
            frictions: records.frictions,
            today: LocalDate(year: 2026, month: 3, day: 11),
            zone: zone
        )
        let cards = InsightEngine.generate(input)
        let expected = try loadExpectedFixture()

        XCTAssertEqual(cards.count, expected.count, "卡片数量不符")
        for (actual, exp) in zip(cards, expected) {
            XCTAssertEqual(actual.id, exp.id)
            XCTAssertEqual(actual.templateId, exp.templateId)
            XCTAssertEqual(actual.category.rawValue, exp.category)
            XCTAssertEqual(actual.windowStart.isoString, exp.windowStart)
            XCTAssertEqual(actual.windowEnd.isoString, exp.windowEnd)
            XCTAssertEqual(actual.involvedTypes, exp.involvedTypes)
            XCTAssertEqual(actual.params, exp.params)
            XCTAssertEqual(actual.severity.rawValue, exp.severity)
            // 渲染必须成功（模板存在）且不含残留占位。
            let rendered = InsightTemplates.render(actual, language: .zh)
            XCTAssertNotNil(rendered, "卡片 \(actual.templateId) 渲染失败")
            XCTAssertFalse(rendered?.contains("{") ?? true)
        }
    }

    // MARK: - Fixture 加载

    private struct DecodedRecords {
        let checkIns: [DailyCheckIn]
        let episodes: [AnxietyEpisode]
        let medications: [MedicationLog]
        let sleeps: [SleepSession]
        let frictions: [StudyFrictionLog]
    }

    // 用现有 *BackupDTO 解码 fixture（字段名与备份一致），再映射成领域模型。
    private struct RecordsFixtureDTO: Decodable {
        let dailyCheckIns: [DailyCheckInBackupDTO]
        let anxietyEpisodes: [AnxietyEpisodeBackupDTO]
        let medicationLogs: [MedicationLogBackupDTO]
        let studyFrictionLogs: [StudyFrictionLogBackupDTO]
        let sleepSessions: [SleepSessionBackupDTO]
    }

    private func loadRecordsFixture() throws -> DecodedRecords {
        let data = try fixtureData(resource: "records_sample")
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        let dto = try decoder.decode(RecordsFixtureDTO.self, from: data)
        return DecodedRecords(
            checkIns: dto.dailyCheckIns.map { d in
                DailyCheckIn(
                    id: d.id, date: d.date, moodScore: d.moodScore, anxietyScore: d.anxietyScore,
                    energyScore: d.energyScore, sleepHours: d.sleepHours, sleepQuality: d.sleepQuality,
                    bodyStatus: d.bodyStatus, startupDifficulty: d.startupDifficulty, note: d.note,
                    tags: d.tags, createdAt: d.createdAt, updatedAt: d.updatedAt ?? d.createdAt
                )
            },
            episodes: dto.anxietyEpisodes.map { d in
                AnxietyEpisode(
                    id: d.id, startTime: d.startTime, endTime: d.endTime, intensity: d.intensity,
                    symptoms: d.symptoms, triggers: d.triggers, copingActions: d.copingActions,
                    medicationTaken: d.medicationTaken, note: d.note, tags: d.tags,
                    createdAt: d.createdAt, updatedAt: d.updatedAt
                )
            },
            medications: dto.medicationLogs.map { d in
                MedicationLog(
                    id: d.id, time: d.time, medicineName: d.medicineName, doseText: d.doseText,
                    reason: d.reason, effectOnsetMinutes: d.effectOnsetMinutes, sedationLevel: d.sedationLevel,
                    sedationDurationHours: d.sedationDurationHours, sideEffects: d.sideEffects,
                    note: d.note, tags: d.tags, createdAt: d.createdAt, updatedAt: d.updatedAt
                )
            },
            sleeps: dto.sleepSessions.map { d in
                SleepSession(
                    id: d.id, startTime: d.startTime, endTime: d.endTime, durationMinutes: d.durationMinutes,
                    sleepType: d.sleepType, sleepQuality: d.sleepQuality, wakeEnergy: d.wakeEnergy,
                    wakeMood: d.wakeMood, preSleepState: d.preSleepState, afterWakeState: d.afterWakeState,
                    relatedMedication: d.relatedMedication, relatedAnxiety: d.relatedAnxiety,
                    relatedIllness: d.relatedIllness, note: d.note, isSampleData: d.isSampleData,
                    source: d.source, externalId: d.externalId, importedAt: d.importedAt,
                    createdAt: d.createdAt, updatedAt: d.updatedAt
                )
            },
            frictions: dto.studyFrictionLogs.map { d in
                StudyFrictionLog(
                    id: d.id, time: d.time, subject: d.subject, plannedTask: d.plannedTask,
                    frictionTypes: d.frictionTypes, minimumNextStep: d.minimumNextStep,
                    completedMinimumStep: d.completedMinimumStep, note: d.note,
                    createdAt: d.createdAt, updatedAt: d.updatedAt
                )
            }
        )
    }

    private struct ExpectedCard: Decodable {
        let id: String
        let templateId: String
        let category: String
        let windowStart: String
        let windowEnd: String
        let involvedTypes: [String]
        let params: [String: String]
        let severity: String
    }

    private struct ExpectedFixture: Decodable {
        let cards: [ExpectedCard]
    }

    private func loadExpectedFixture() throws -> [ExpectedCard] {
        let data = try fixtureData(resource: "insight_expected")
        return try JSONDecoder().decode(ExpectedFixture.self, from: data).cards
    }

    // 从测试 bundle 取 JSON 资源数据；找不到则跳过（fixture 未打进 bundle 时不误判失败）。
    private func fixtureData(resource: String) throws -> Data {
        let bundle = Bundle(for: type(of: self))
        guard let url = bundle.url(forResource: resource, withExtension: "json") else {
            throw XCTSkip("测试 bundle 未包含 \(resource).json 资源")
        }
        return try Data(contentsOf: url)
    }
}
