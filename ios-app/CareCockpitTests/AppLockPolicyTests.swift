import SwiftUI
import XCTest
@testable import CareCockpit

final class AppLockPolicyTests: XCTestCase {
    func testLockPolicyLocksWhenInactiveAndEnabled() {
        XCTAssertTrue(AppLockPolicy.shouldLock(scenePhase: .inactive, isLockEnabled: true))
        XCTAssertTrue(AppLockPolicy.shouldShowPrivacyShield(scenePhase: .inactive, isLockEnabled: true))
    }

    func testLockPolicyDoesNotLockWhenDisabled() {
        XCTAssertFalse(AppLockPolicy.shouldLock(scenePhase: .background, isLockEnabled: false))
        XCTAssertFalse(AppLockPolicy.shouldShowPrivacyShield(scenePhase: .background, isLockEnabled: false))
    }
}
