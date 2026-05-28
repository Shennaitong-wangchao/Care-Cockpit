import SwiftData
import SwiftUI

struct RootView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]

    private var hasAcceptedDisclaimer: Bool {
        settings.first?.hasAcceptedDisclaimer ?? false
    }

    var body: some View {
        Group {
            if hasAcceptedDisclaimer {
                MainTabView()
            } else {
                OnboardingView()
            }
        }
        .onAppear(perform: ensureSettings)
    }

    private func ensureSettings() {
        guard settings.isEmpty else { return }
        modelContext.insert(AppSettings())
        try? modelContext.save()
    }
}

#Preview {
    RootView()
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, AppSettings.self], inMemory: true)
}

