import SwiftData
import SwiftUI

struct RootView: View {
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]
    @StateObject private var lockManager = AppLockManager()
    @StateObject private var entitlementManager = EntitlementManager()
    @State private var isPrivacyShieldVisible = false

    private var hasAcceptedDisclaimer: Bool {
        settings.first?.hasAcceptedDisclaimer ?? false
    }

    private var isAppLockEnabled: Bool {
        settings.first?.isAppLockEnabled == true
    }

    var body: some View {
        Group {
            if !hasAcceptedDisclaimer {
                OnboardingView()
            } else if isAppLockEnabled && !lockManager.isUnlocked {
                LockView(lockManager: lockManager)
            } else {
                MainTabView()
            }
        }
        .onAppear(perform: bootstrap)
        .environmentObject(entitlementManager)
        .overlay {
            if isPrivacyShieldVisible {
                PrivacyShieldView()
            }
        }
        .onChange(of: scenePhase) { _, newPhase in
            if AppLockPolicy.shouldLock(scenePhase: newPhase, isLockEnabled: isAppLockEnabled) {
                lockManager.lock()
            }
            isPrivacyShieldVisible = AppLockPolicy.shouldShowPrivacyShield(
                scenePhase: newPhase,
                isLockEnabled: isAppLockEnabled
            )
        }
    }

    private func bootstrap() {
        entitlementManager.bootstrap()
        ensureSettings()
    }

    private func ensureSettings() {
        guard settings.isEmpty else { return }
        modelContext.insert(AppSettings())
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("初始化应用设置失败: \(error.localizedDescription)")
        }
    }
}

#Preview {
    RootView()
        .environment(AppRouter())
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
