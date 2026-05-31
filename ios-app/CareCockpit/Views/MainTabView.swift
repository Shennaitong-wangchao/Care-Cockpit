import SwiftUI

enum MainTab: Hashable {
    case dashboard
    case records
    case report
    case settings
}

struct MainTabView: View {
    @State private var selectedTab: MainTab = .dashboard

    var body: some View {
        TabView(selection: $selectedTab) {
            NavigationStack {
                DashboardView {
                    selectedTab = .report
                }
            }
            .tabItem {
                Label("今日", systemImage: "gauge.with.dots.needle.bottom.50percent")
            }
            .tag(MainTab.dashboard)

            NavigationStack {
                RecordsHomeView()
            }
            .tabItem {
                Label("记录", systemImage: "list.bullet.rectangle")
            }
            .tag(MainTab.records)

            NavigationStack {
                ReportView()
            }
            .tabItem {
                Label("复查包", systemImage: "doc.text")
            }
            .tag(MainTab.report)

            NavigationStack {
                SettingsView()
            }
            .tabItem {
                Label("设置", systemImage: "gearshape")
            }
            .tag(MainTab.settings)
        }
    }
}

#Preview {
    MainTabView()
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self, SafetyCard.self, EmergencyInfoCard.self, ExportProfile.self], inMemory: true)
}
