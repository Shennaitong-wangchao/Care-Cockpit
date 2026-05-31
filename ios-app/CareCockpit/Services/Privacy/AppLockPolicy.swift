import SwiftUI

enum AppLockPolicy {
    static func shouldLock(scenePhase: ScenePhase, isLockEnabled: Bool) -> Bool {
        guard isLockEnabled else { return false }
        return scenePhase == .inactive || scenePhase == .background
    }

    static func shouldShowPrivacyShield(scenePhase: ScenePhase, isLockEnabled: Bool) -> Bool {
        guard isLockEnabled else { return false }
        return scenePhase == .inactive || scenePhase == .background
    }
}
