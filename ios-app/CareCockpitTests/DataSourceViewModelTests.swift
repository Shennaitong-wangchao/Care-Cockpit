import XCTest
import SwiftData
@testable import CareCockpit

// 数据源中心（X2）核心逻辑单测（R11）：
// - 来源占比统计（手动/导入计数与占比）
// - 导入结果 → 用户提示映射（含降级语）
// - 删除导入数据只删 healthImport、手录不动
// - 同意流降级：能力不可用时开关不开、给降级提示（R12）
// provider/importer 用 fake 注入，纯逻辑可测，不依赖真实健康框架。
final class DataSourceViewModelTests: XCTestCase {

    // MARK: - 测试替身

    // 可配置的 fake provider：控制可用性、授权状态、授权结果。
    private struct FakeHealthProvider: HealthDataProviding {
        var available: Bool
        var status: HealthAuthStatus
        var grantsAuthorization: Bool

        func isAvailable() -> Bool { available }
        func authorizationStatus() async -> HealthAuthStatus { status }
        func requestAuthorization() async -> Bool { grantsAuthorization }
        func readSleepSessions(since: Date) async throws -> [ImportedSleepSample] { [] }
    }

    // 返回固定结果的 fake importer。
    private struct FakeImporter: SleepImporting {
        let outcome: SleepImportOutcome
        func runImport(existingSessions: [SleepSession], into context: ModelContext) async -> SleepImportOutcome {
            outcome
        }
    }

    // 必须强引用住 container：只返回 mainContext 会让 ModelContainer 在 makeContext 返回后释放，
    // 之后对 context 的 insert/save 会访问已释放的后端存储而硬崩（BackupServiceTests 把 container
    // 留在测试函数作用域里所以没事）。这里用实例属性持有，随每个测试方法生命周期存活。
    private var retainedContainer: ModelContainer?

    @MainActor
    private func makeContext() throws -> ModelContext {
        // 用完整的 8 模型 schema（ModelContainerFactory.schema），不能只放局部模型。
        let configuration = ModelConfiguration(schema: ModelContainerFactory.schema, isStoredInMemoryOnly: true)
        let container = try ModelContainer(for: ModelContainerFactory.schema, configurations: [configuration])
        retainedContainer = container
        return container.mainContext
    }

    // 在主 actor 上释放容器：container 在 @MainActor 的 makeContext 里创建并绑定主 actor，
    // 若在非主 actor 的 tearDown 里释放，SwiftData 内存后端偶发 teardown SIGSEGV（flaky）。
    // 用 @MainActor tearDown 保证释放点与创建点同 actor。
    @MainActor
    override func tearDown() {
        retainedContainer = nil
        super.tearDown()
    }

    // MARK: - 来源占比

    func testBreakdownCountsManualAndImported() {
        let sessions = [
            SleepSession(source: .manual),
            SleepSession(source: .manual),
            SleepSession(source: .healthImport),
            SleepSession(source: .healthImport),
            SleepSession(source: .healthImport)
        ]
        let breakdown = DataSourceViewModel.SleepSourceBreakdown.make(from: sessions)
        XCTAssertEqual(breakdown.manualCount, 2)
        XCTAssertEqual(breakdown.importedCount, 3)
        XCTAssertEqual(breakdown.total, 5)
        XCTAssertEqual(breakdown.importedFraction, 0.6, accuracy: 0.0001)
    }

    func testBreakdownEmptyHasZeroFraction() {
        let breakdown = DataSourceViewModel.SleepSourceBreakdown.make(from: [])
        XCTAssertEqual(breakdown.total, 0)
        XCTAssertEqual(breakdown.importedFraction, 0)
    }

    // MARK: - 结果映射

    func testMessageForCompletedWithChanges() {
        let message = DataSourceViewModel.message(for: .completed(.init(added: 2, updated: 1, skipped: 3)))
        XCTAssertEqual(message.kind, .success)
        XCTAssertTrue(message.text.contains("新增 2 条"))
        XCTAssertTrue(message.text.contains("更新 1 条"))
        XCTAssertTrue(message.text.contains("跳过 3 条"))
    }

    func testMessageForCompletedNoChangeIsNotice() {
        let message = DataSourceViewModel.message(for: .completed(.init(added: 0, updated: 0, skipped: 4)))
        XCTAssertEqual(message.kind, .notice)
    }

    func testMessageForDegradedOutcomes() {
        XCTAssertEqual(DataSourceViewModel.message(for: .unavailable).kind, .notice)
        XCTAssertEqual(DataSourceViewModel.message(for: .notAuthorized).kind, .notice)
        XCTAssertEqual(DataSourceViewModel.message(for: .failed(message: "x")).kind, .error)
    }

    // MARK: - 删除导入数据

    @MainActor
    func testDeleteImportedRemovesOnlyHealthImport() throws {
        let context = try makeContext()
        let manual = SleepSession(source: .manual)
        let imported1 = SleepSession(source: .healthImport, externalId: "a")
        let imported2 = SleepSession(source: .healthImport, externalId: "b")
        [manual, imported1, imported2].forEach(context.insert)
        try context.save()

        let viewModel = DataSourceViewModel()
        viewModel.deleteAllImportedData(sessions: [manual, imported1, imported2], context: context)

        let remaining = try context.fetch(FetchDescriptor<SleepSession>())
        XCTAssertEqual(remaining.count, 1)
        XCTAssertEqual(remaining.first?.source, .manual)
        XCTAssertEqual(viewModel.resultMessage?.kind, .success)
    }

    @MainActor
    func testDeleteImportedWhenNoneGivesNotice() throws {
        let context = try makeContext()
        let manual = SleepSession(source: .manual)
        context.insert(manual)
        try context.save()

        let viewModel = DataSourceViewModel()
        viewModel.deleteAllImportedData(sessions: [manual], context: context)
        XCTAssertEqual(viewModel.resultMessage?.kind, .notice)
    }

    // MARK: - 同意流降级（R12）

    @MainActor
    func testToggleOnWhenUnavailableStaysOffWithNotice() throws {
        let context = try makeContext()
        let settings = AppSettings(hasAcceptedDisclaimer: true)
        context.insert(settings)

        let viewModel = DataSourceViewModel(
            provider: FakeHealthProvider(available: false, status: .unavailable, grantsAuthorization: false)
        )
        viewModel.onToggleSleepConsent(to: true, settings: settings, context: context)

        // 能力缺失：不进入说明屏、不开启、给降级提示。
        XCTAssertFalse(viewModel.isShowingConsentExplanation)
        XCTAssertFalse(settings.healthDataConsent.sleep)
        XCTAssertEqual(viewModel.resultMessage?.kind, .notice)
    }

    @MainActor
    func testToggleOnWhenAvailableShowsExplanation() throws {
        let context = try makeContext()
        let settings = AppSettings(hasAcceptedDisclaimer: true)
        context.insert(settings)

        let viewModel = DataSourceViewModel(
            provider: FakeHealthProvider(available: true, status: .notDetermined, grantsAuthorization: true)
        )
        viewModel.onToggleSleepConsent(to: true, settings: settings, context: context)
        // 可用：弹说明屏，但此时还没写开关（要等授权成功）。
        XCTAssertTrue(viewModel.isShowingConsentExplanation)
        XCTAssertFalse(settings.healthDataConsent.sleep)
    }

    @MainActor
    func testConfirmEnableWritesConsentWhenGranted() async throws {
        let context = try makeContext()
        let settings = AppSettings(hasAcceptedDisclaimer: true)
        context.insert(settings)

        let viewModel = DataSourceViewModel(
            provider: FakeHealthProvider(available: true, status: .authorized, grantsAuthorization: true)
        )
        await viewModel.confirmEnableSleepConsent(settings: settings, context: context)
        XCTAssertTrue(settings.healthDataConsent.sleep)
        XCTAssertEqual(viewModel.resultMessage?.kind, .success)
    }

    @MainActor
    func testConfirmEnableKeepsOffWhenDenied() async throws {
        let context = try makeContext()
        let settings = AppSettings(hasAcceptedDisclaimer: true)
        context.insert(settings)

        let viewModel = DataSourceViewModel(
            provider: FakeHealthProvider(available: true, status: .denied, grantsAuthorization: false)
        )
        await viewModel.confirmEnableSleepConsent(settings: settings, context: context)
        XCTAssertFalse(settings.healthDataConsent.sleep)
        XCTAssertEqual(viewModel.resultMessage?.kind, .notice)
    }

    @MainActor
    func testToggleOffWritesConsentFalse() throws {
        let context = try makeContext()
        let settings = AppSettings(hasAcceptedDisclaimer: true)
        settings.healthDataConsent = HealthDataConsent(sleep: true)
        context.insert(settings)

        let viewModel = DataSourceViewModel()
        viewModel.onToggleSleepConsent(to: false, settings: settings, context: context)
        XCTAssertFalse(settings.healthDataConsent.sleep)
    }

    // MARK: - 立即同步（注入 fake importer）

    @MainActor
    func testSyncNowUsesImporterOutcome() async throws {
        let context = try makeContext()
        let viewModel = DataSourceViewModel(
            provider: FakeHealthProvider(available: true, status: .authorized, grantsAuthorization: true),
            importer: FakeImporter(outcome: .completed(.init(added: 1, updated: 0, skipped: 0)))
        )
        await viewModel.syncNow(existingSessions: [], context: context)
        XCTAssertEqual(viewModel.resultMessage?.kind, .success)
        XCTAssertFalse(viewModel.isSyncing)
    }
}
