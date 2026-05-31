import XCTest
@testable import CareCockpit

// SleepImportService 去重收敛逻辑单测（A1 / 契约 §1.2 / R11、R12）。
// 用 fake provider 注入，不触碰 HealthKit，覆盖：去重幂等、手录重叠跳过、归日复用、降级返回空不崩。
final class SleepImportServiceTests: XCTestCase {

    private let calendar = Calendar(identifier: .gregorian)
    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    // MARK: Fake provider（按需注入不同能力/授权/数据，模拟真实与降级路径）

    private struct FakeHealthProvider: HealthDataProviding {
        var available: Bool = true
        var status: HealthAuthStatus = .authorized
        var samples: [ImportedSleepSample] = []
        var throwsOnRead: Bool = false

        func isAvailable() -> Bool { available }
        func authorizationStatus() async -> HealthAuthStatus { status }
        func requestAuthorization() async -> Bool { status == .authorized }
        func readSleepSessions(since: Date) async throws -> [ImportedSleepSample] {
            if throwsOnRead {
                throw NSError(domain: "test", code: 1)
            }
            return samples
        }
    }

    private func sample(externalId: String, startHour: Double, endHour: Double, sourceApp: String? = nil) -> ImportedSleepSample {
        let day = calendar.startOfDay(for: now)
        return ImportedSleepSample(
            externalId: externalId,
            start: day.addingTimeInterval(startHour * 3_600),
            end: day.addingTimeInterval(endHour * 3_600),
            sourceApp: sourceApp
        )
    }

    // MARK: 去重 / 幂等

    func testNewSampleProducesInsert() {
        let s = sample(externalId: "hk-1", startHour: 23, endHour: 31) // 跨午夜
        let decisions = SleepImportService.resolve(samples: [s], existing: [], now: now)
        XCTAssertEqual(decisions, [.insert(s)])
    }

    func testSameExternalIdProducesUpdateNotInsert() {
        let s = sample(externalId: "hk-1", startHour: 23, endHour: 31)
        let existing = SleepImportService.makeSession(from: s, now: now)
        let decisions = SleepImportService.resolve(samples: [s], existing: [existing], now: now)
        XCTAssertEqual(decisions, [.update(existingID: existing.id, sample: s)])
    }

    func testImportIsIdempotent() {
        // 同一批样本导入两次：第一次 insert 落库后，第二次应全部变 update，不产生新增（幂等增量同步）。
        let s = sample(externalId: "hk-1", startHour: 1, endHour: 8)
        let first = SleepImportService.resolve(samples: [s], existing: [], now: now)
        XCTAssertEqual(first, [.insert(s)])

        let landed = SleepImportService.makeSession(from: s, now: now)
        let second = SleepImportService.resolve(samples: [s], existing: [landed], now: now)
        XCTAssertEqual(second, [.update(existingID: landed.id, sample: s)])
    }

    // MARK: 手录重叠跳过（手录优先）

    func testOverlapWithManualSessionIsSkipped() {
        let day = calendar.startOfDay(for: now)
        let manual = SleepSession(
            startTime: day.addingTimeInterval(0 * 3_600),
            endTime: day.addingTimeInterval(7 * 3_600),
            source: .manual
        )
        let s = sample(externalId: "hk-1", startHour: 6, endHour: 9) // 与手录 [0,7) 有交集
        let decisions = SleepImportService.resolve(samples: [s], existing: [manual], now: now)
        XCTAssertEqual(decisions, [.skip(s, reason: .overlapsManual)])
    }

    func testNonOverlappingWithManualIsInserted() {
        let day = calendar.startOfDay(for: now)
        let manual = SleepSession(
            startTime: day.addingTimeInterval(0 * 3_600),
            endTime: day.addingTimeInterval(7 * 3_600),
            source: .manual
        )
        let s = sample(externalId: "hk-1", startHour: 13, endHour: 14) // 午睡，不与夜觉重叠
        let decisions = SleepImportService.resolve(samples: [s], existing: [manual], now: now)
        XCTAssertEqual(decisions, [.insert(s)])
    }

    func testExternalIdMatchWinsOverManualOverlap() {
        // 已导入记录即便与某手录区间重叠，命中 externalId 仍走 update（幂等优先于重叠判断）。
        let day = calendar.startOfDay(for: now)
        let s = sample(externalId: "hk-1", startHour: 1, endHour: 8)
        let imported = SleepImportService.makeSession(from: s, now: now)
        let manual = SleepSession(
            startTime: day.addingTimeInterval(0 * 3_600),
            endTime: day.addingTimeInterval(9 * 3_600),
            source: .manual
        )
        let decisions = SleepImportService.resolve(samples: [s], existing: [imported, manual], now: now)
        XCTAssertEqual(decisions, [.update(existingID: imported.id, sample: s)])
    }

    func testManualWithDurationOnlyStillDetectsOverlap() {
        // 手录只填时长无 endTime 时，区间由 durationMinutes 推算，仍能挡住重叠导入。
        let day = calendar.startOfDay(for: now)
        let manual = SleepSession(
            startTime: day.addingTimeInterval(0 * 3_600),
            endTime: nil,
            durationMinutes: 420, // 7 小时 → [0,7)
            source: .manual
        )
        let s = sample(externalId: "hk-1", startHour: 6, endHour: 9)
        let decisions = SleepImportService.resolve(samples: [s], existing: [manual], now: now)
        XCTAssertEqual(decisions, [.skip(s, reason: .overlapsManual)])
    }

    // MARK: 生成对象 / 归日复用

    func testMakeSessionMarksHealthImportWithNeutralDefaults() {
        let s = sample(externalId: "hk-1", startHour: 23, endHour: 31, sourceApp: "Apple Watch")
        let session = SleepImportService.makeSession(from: s, now: now)
        XCTAssertEqual(session.source, .healthImport)
        XCTAssertEqual(session.externalId, "hk-1")
        XCTAssertEqual(session.importedAt, now)
        XCTAssertEqual(session.sleepType, "夜间睡眠")
        // 健康库无主观数据 → 中性默认 5。
        XCTAssertEqual(session.sleepQuality, 5)
        XCTAssertEqual(session.wakeEnergy, 5)
        XCTAssertEqual(session.wakeMood, 5)
        XCTAssertTrue(session.note.contains("Apple Watch"))
    }

    func testImportedSessionAttributesToWakeDay() {
        // 归日不在 SleepImportService 内做：落库对象交给现有 Aggregator，跨午夜归醒来日。
        let day = calendar.startOfDay(for: now)
        let s = sample(externalId: "hk-1", startHour: 23, endHour: 31) // 今天 23:00 → 次日 07:00 醒
        let session = SleepImportService.makeSession(from: s, now: now)
        let attributed = SleepSessionAggregator.attributionDate(for: session, calendar: calendar)
        let wakeDay = calendar.date(byAdding: .day, value: 1, to: day)!
        XCTAssertTrue(calendar.isDate(attributed, inSameDayAs: wakeDay))
    }

    func testApplyUpdateRefreshesTimesAndImportedAt() {
        let original = sample(externalId: "hk-1", startHour: 1, endHour: 8)
        let session = SleepImportService.makeSession(from: original, now: now)
        let later = now.addingTimeInterval(3_600)
        let revised = sample(externalId: "hk-1", startHour: 1, endHour: 8.5)

        SleepImportService.applyUpdate(to: session, with: revised, now: later)
        XCTAssertEqual(session.startTime, revised.start)
        XCTAssertEqual(session.endTime, revised.end)
        XCTAssertEqual(session.importedAt, later)
        XCTAssertEqual(session.source, .healthImport) // 来源不被更新改动
    }

    // MARK: 降级（R12）——provider 不可用/未授权/出错，返回空不崩

    func testImportReturnsEmptyWhenProviderUnavailable() async {
        let provider = FakeHealthProvider(available: false)
        let decisions = await SleepImportService.importSleep(using: provider, existing: [], since: now, now: now)
        XCTAssertTrue(decisions.isEmpty)
    }

    func testImportReturnsEmptyWhenDenied() async {
        let provider = FakeHealthProvider(status: .denied)
        let decisions = await SleepImportService.importSleep(using: provider, existing: [], since: now, now: now)
        XCTAssertTrue(decisions.isEmpty)
    }

    func testImportReturnsEmptyWhenReadThrows() async {
        let provider = FakeHealthProvider(throwsOnRead: true)
        let decisions = await SleepImportService.importSleep(using: provider, existing: [], since: now, now: now)
        XCTAssertTrue(decisions.isEmpty)
    }

    func testImportResolvesDecisionsWhenAuthorized() async {
        let s = sample(externalId: "hk-1", startHour: 23, endHour: 31)
        let provider = FakeHealthProvider(status: .authorized, samples: [s])
        let decisions = await SleepImportService.importSleep(using: provider, existing: [], since: now, now: now)
        XCTAssertEqual(decisions, [.insert(s)])
    }

    func testImportWorksWhenNotDetermined() async {
        // 读权限态不暴露，notDetermined 也尝试读，以能否读到为准。
        let s = sample(externalId: "hk-1", startHour: 1, endHour: 8)
        let provider = FakeHealthProvider(status: .notDetermined, samples: [s])
        let decisions = await SleepImportService.importSleep(using: provider, existing: [], since: now, now: now)
        XCTAssertEqual(decisions, [.insert(s)])
    }

    // MARK: SleepSampleMerger 合并 / 阶段重建

    func testMergerCombinesContiguousIntervals() {
        let day = calendar.startOfDay(for: now)
        // 三段连续 asleep 阶段，间隔均 < 60 分钟 → 合并成一觉。
        let intervals: [SleepSampleMerger.RawInterval] = [
            .init(start: day.addingTimeInterval(23 * 3_600), end: day.addingTimeInterval(24 * 3_600)),
            .init(start: day.addingTimeInterval(24 * 3_600 + 600), end: day.addingTimeInterval(27 * 3_600)),
            .init(start: day.addingTimeInterval(27 * 3_600 + 300), end: day.addingTimeInterval(31 * 3_600))
        ]
        let merged = SleepSampleMerger.merge(intervals)
        XCTAssertEqual(merged.count, 1)
        XCTAssertEqual(merged.first?.start, day.addingTimeInterval(23 * 3_600))
        XCTAssertEqual(merged.first?.end, day.addingTimeInterval(31 * 3_600))
    }

    func testMergerSplitsWhenGapExceedsThreshold() {
        let day = calendar.startOfDay(for: now)
        // 夜觉与午睡间隔数小时 > 阈值 → 切成两觉。
        let intervals: [SleepSampleMerger.RawInterval] = [
            .init(start: day.addingTimeInterval(1 * 3_600), end: day.addingTimeInterval(8 * 3_600)),
            .init(start: day.addingTimeInterval(13 * 3_600), end: day.addingTimeInterval(14 * 3_600))
        ]
        let merged = SleepSampleMerger.merge(intervals)
        XCTAssertEqual(merged.count, 2)
    }

    func testMergerDropsInvalidIntervals() {
        let day = calendar.startOfDay(for: now)
        let intervals: [SleepSampleMerger.RawInterval] = [
            .init(start: day.addingTimeInterval(2 * 3_600), end: day.addingTimeInterval(2 * 3_600)), // 零长
            .init(start: day.addingTimeInterval(4 * 3_600), end: day.addingTimeInterval(3 * 3_600))  // 倒序
        ]
        XCTAssertTrue(SleepSampleMerger.merge(intervals).isEmpty)
    }

    func testMergerExternalIdIsStableAndIdempotent() {
        let day = calendar.startOfDay(for: now)
        let start = day.addingTimeInterval(1 * 3_600)
        let end = day.addingTimeInterval(8 * 3_600)
        let a = SleepSampleMerger.makeExternalId(start: start, end: end)
        let b = SleepSampleMerger.makeExternalId(start: start, end: end)
        XCTAssertEqual(a, b) // 同起止 → 同键，保证幂等
    }

    func testMergerReturnsEmptyForNoInput() {
        XCTAssertTrue(SleepSampleMerger.merge([]).isEmpty)
    }
}
