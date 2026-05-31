import SwiftUI

enum MainTab: Hashable {
    case dashboard
    case records
    case report
    case settings
}

struct MainTabView: View {
    @State private var selectedTab: MainTab = .dashboard
    // 深链路由（WS-4.3 / WS-4.4）：从 onOpenURL / App Intents 投递的待处理意图，在此消费。
    @Environment(AppRouter.self) private var router
    // 由深链触发的快记表单；与 Dashboard 的 sheet 解耦，避免跨 View 状态纠缠。
    @State private var routedSheet: RoutedRecordSheet?
    // 由深链触发的危机界面（D2/R7）：直达，全屏覆盖。
    @State private var showingRoutedCrisis = false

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
        // 进入即消费一次（冷启动场景：Widget/Siri 唤起 App 时 pendingLink 已就位）。
        .onAppear { consumePendingLink() }
        // 运行中再次投递（热启动场景）。
        .onChange(of: router.pendingLink) { _, _ in consumePendingLink() }
        .sheet(item: $routedSheet) { sheet in
            NavigationStack {
                switch sheet {
                case .episode:
                    AnxietyEpisodeFormView()
                case .medication:
                    MedicationLogFormView()
                case .checkIn:
                    DailyCheckInFormView()
                case .sleep:
                    SleepSessionFormView()
                case .friction:
                    StudyFrictionFormView()
                }
            }
        }
        // 危机界面全屏覆盖：极简、专注（D4），并守 R7 置顶急救。
        .fullScreenCover(isPresented: $showingRoutedCrisis) {
            NavigationStack {
                CrisisView()
            }
        }
    }

    // 把待处理深链翻译成具体 UI 动作，然后清空，避免重复触发。
    private func consumePendingLink() {
        guard let link = router.pendingLink else { return }
        switch link {
        case .crisis:
            showingRoutedCrisis = true
        case .newAnxietyEpisode:
            selectedTab = .records
            routedSheet = .episode
        case .newMedicationLog:
            selectedTab = .records
            routedSheet = .medication
        case .newDailyCheckIn:
            selectedTab = .dashboard
            routedSheet = .checkIn
        case .newSleepSession:
            selectedTab = .records
            routedSheet = .sleep
        case .newStudyFriction:
            selectedTab = .records
            routedSheet = .friction
        }
        router.consume()
    }
}

// 深链可打开的快记表单种类。
private enum RoutedRecordSheet: String, Identifiable {
    case episode
    case medication
    case checkIn
    case sleep
    case friction

    var id: String { rawValue }
}

#Preview {
    MainTabView()
        .environment(AppRouter())
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self, SafetyCard.self, EmergencyInfoCard.self, ExportProfile.self], inMemory: true)
}
