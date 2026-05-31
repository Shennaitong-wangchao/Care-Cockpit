import XCTest
@testable import CareCockpit

final class EntitlementStoreTests: XCTestCase {
    private var defaults: UserDefaults!
    private var suiteName: String!

    override func setUp() {
        super.setUp()
        suiteName = "EntitlementStoreTests.\(UUID().uuidString)"
        defaults = UserDefaults(suiteName: suiteName)
    }

    override func tearDown() {
        defaults.removePersistentDomain(forName: suiteName)
        defaults = nil
        suiteName = nil
        super.tearDown()
    }

    func testInstallDateRecordedOnFirstCall() {
        XCTAssertNil(EntitlementStore.installDate(defaults: defaults))

        let now = Date(timeIntervalSince1970: 1_700_000_000)
        let recorded = EntitlementStore.recordInstallDateIfNeeded(now: now, defaults: defaults)

        XCTAssertEqual(recorded.timeIntervalSince1970, now.timeIntervalSince1970, accuracy: 0.001)
        XCTAssertEqual(EntitlementStore.installDate(defaults: defaults)?.timeIntervalSince1970 ?? 0, now.timeIntervalSince1970, accuracy: 0.001)
    }

    func testInstallDateNotOverwrittenOnSecondCall() {
        let first = Date(timeIntervalSince1970: 1_700_000_000)
        EntitlementStore.recordInstallDateIfNeeded(now: first, defaults: defaults)

        let later = Date(timeIntervalSince1970: 1_800_000_000)
        let returned = EntitlementStore.recordInstallDateIfNeeded(now: later, defaults: defaults)

        // 二次调用必须返回首装日期,不能被覆盖——否则老用户识别失效。
        XCTAssertEqual(returned.timeIntervalSince1970, first.timeIntervalSince1970, accuracy: 0.001)
    }

    func testGrandfatheredRoundTrip() {
        XCTAssertFalse(EntitlementStore.isGrandfathered(defaults: defaults))

        EntitlementStore.setGrandfathered(true, defaults: defaults)
        XCTAssertTrue(EntitlementStore.isGrandfathered(defaults: defaults))

        EntitlementStore.setGrandfathered(false, defaults: defaults)
        XCTAssertFalse(EntitlementStore.isGrandfathered(defaults: defaults))
    }

    func testMigrationRecoveryRoundTrip() {
        XCTAssertFalse(EntitlementStore.didRecoverFromMigration(defaults: defaults))
        XCTAssertNil(EntitlementStore.recoveredStorePath(defaults: defaults))

        EntitlementStore.recordMigrationRecovery(storePath: "/tmp/recovered", defaults: defaults)
        XCTAssertTrue(EntitlementStore.didRecoverFromMigration(defaults: defaults))
        XCTAssertEqual(EntitlementStore.recoveredStorePath(defaults: defaults), "/tmp/recovered")

        EntitlementStore.clearMigrationRecovery(defaults: defaults)
        XCTAssertFalse(EntitlementStore.didRecoverFromMigration(defaults: defaults))
        XCTAssertNil(EntitlementStore.recoveredStorePath(defaults: defaults))
    }

    // 锁定当前契约:本期所有 Feature 必须解锁。接 StoreKit 时若误改默认值,此测试会失败提醒。
    @MainActor
    func testAllFeaturesUnlockedThisPhase() {
        let manager = EntitlementManager(defaults: defaults)
        let features: [EntitlementManager.Feature] = [.advancedTrends, .doctorVisitPacketPDF, .weeklyReview, .reminders]
        for feature in features {
            XCTAssertTrue(manager.isUnlocked(feature))
        }
    }

    @MainActor
    func testBootstrapSeedsInstallDateAndLoadsGrandfather() {
        EntitlementStore.setGrandfathered(true, defaults: defaults)
        let manager = EntitlementManager(defaults: defaults)

        let now = Date(timeIntervalSince1970: 1_700_000_000)
        manager.bootstrap(now: now)

        XCTAssertEqual(EntitlementStore.installDate(defaults: defaults)?.timeIntervalSince1970 ?? 0, now.timeIntervalSince1970, accuracy: 0.001)
        XCTAssertTrue(manager.isGrandfathered)
    }
}
