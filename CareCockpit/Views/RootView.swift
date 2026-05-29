import SwiftData
import SwiftUI

struct RootView: View {
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]
    @StateObject private var lockManager = AppLockManager()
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
        .onAppear(perform: ensureSettings)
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

    private func ensureSettings() {
        guard settings.isEmpty else { return }
        modelContext.insert(AppSettings())
        try? modelContext.save()
    }
}

#Preview {
    RootView()
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
