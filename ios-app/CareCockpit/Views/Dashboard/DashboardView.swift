import SwiftData
import SwiftUI

struct DashboardView: View {
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]
    let openReport: () -> Void

    @State private var activeSheet: DashboardSheet?
    // 危机界面入口（D1）：常驻显著位置，随时一键直达。
    @State private var showingCrisis = false

    private var todayCheckIn: DailyCheckIn? {
        checkIns.first { Calendar.current.isDateInToday($0.date) }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("先记录事实，不审判自己。")
                    .font(.callout)
                    .foregroundStyle(.secondary)

                crisisEntryButton

                if let todayCheckIn {
                    todaySummary(todayCheckIn)
                    guidance(for: todayCheckIn)
                } else {
                    EmptyStateView(
                        systemImage: "calendar.badge.plus",
                        title: "今天还没有记录",
                        message: "今天还没有记录，先轻轻记一笔。"
                    )
                }

                sleepCard

                Button {
                    activeSheet = .checkIn
                } label: {
                    Label("快速记录今日状态", systemImage: "plus.circle.fill")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)

                VStack(alignment: .leading, spacing: 10) {
                    Text("快捷记录")
                        .font(.headline)

                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
                        quickButton("记录焦虑发作", icon: "waveform.path.ecg") {
                            activeSheet = .episode
                        }
                        quickButton("记录用药", icon: "pills") {
                            activeSheet = .medication
                        }
                        quickButton("记录睡眠", icon: "moon.zzz") {
                            activeSheet = .sleep
                        }
                        quickButton("记录启动困难", icon: "rectangle.and.pencil.and.ellipsis") {
                            activeSheet = .friction
                        }
                        quickButton("生成复查包", icon: "doc.text.magnifyingglass") {
                            openReport()
                        }
                    }
                }
            }
            .padding()
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .navigationTitle("今日状态")
        .sheet(item: $activeSheet) { sheet in
            NavigationStack {
                switch sheet {
                case .checkIn:
                    DailyCheckInFormView(existingCheckIn: todayCheckIn)
                case .episode:
                    AnxietyEpisodeFormView()
                case .medication:
                    MedicationLogFormView()
                case .sleep:
                    SleepSessionFormView()
                case .friction:
                    StudyFrictionFormView()
                }
            }
        }
        // 危机界面用全屏覆盖呈现：极简、专注、最少干扰（D4）。
        .fullScreenCover(isPresented: $showingCrisis) {
            NavigationStack {
                CrisisView()
            }
        }
    }

    // Dashboard 显著位置的危机入口（D1）。高对比、醒目，但不喧宾夺主。
    private var crisisEntryButton: some View {
        Button {
            showingCrisis = true
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "lifepreserver.fill")
                    .font(.title3)
                VStack(alignment: .leading, spacing: 2) {
                    Text("需要帮助")
                        .font(.headline)
                    Text("一键直达急救号码、紧急联系人和你的安全计划")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(DesignTokens.Colors.error.opacity(0.10))
            .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.md, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("需要帮助，打开危机求助界面")
    }

    private func todaySummary(_ checkIn: DailyCheckIn) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
            DashboardCard(
                title: "焦虑",
                value: "\(checkIn.anxietyScore)/10",
                footnote: "一个数字，不代表全部的你。",
                systemImage: "waveform.path.ecg",
                tint: .orange
            )
            DashboardCard(
                title: "精力",
                value: "\(checkIn.energyScore)/10",
                footnote: "累了就休息，恢复也是进度。",
                systemImage: "battery.75percent",
                tint: .green
            )
            DashboardCard(
                title: "睡眠",
                value: String(format: "%.1f 小时", checkIn.sleepHours),
                footnote: "质量 \(checkIn.sleepQuality)/10",
                systemImage: "moon.zzz",
                tint: .blue
            )
            DashboardCard(
                title: "启动困难",
                value: "\(checkIn.startupDifficulty)/10",
                footnote: "先从最小的一步开始。",
                systemImage: "figure.walk.motion",
                tint: .purple
            )
        }
    }

    @ViewBuilder
    private func guidance(for checkIn: DailyCheckIn) -> some View {
        VStack(spacing: 10) {
            if checkIn.anxietyScore >= 7 {
                SafetyBanner(text: "今天焦虑比较高，先把任务难度降下来。", style: .notice)
            }
            if checkIn.energyScore <= 3 {
                SafetyBanner(text: "今天精力不够，先照顾好自己，别硬撑。", style: .calm)
            }
            if checkIn.startupDifficulty >= 7 {
                SafetyBanner(text: "启动困难不是你的错，先从最小的一步开始。", style: .notice)
            }
        }
    }

    private func quickButton(_ title: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label(title, systemImage: icon)
                .font(.callout.weight(.medium))
                .lineLimit(2)
                .minimumScaleFactor(0.82)
                .frame(maxWidth: .infinity, minHeight: 54)
        }
        .buttonStyle(.bordered)
    }

    private var todaySleepSessions: [SleepSession] {
        SleepSessionAggregator.sessions(on: Date(), from: sleepSessions)
    }

    private var sleepCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Label("睡眠", systemImage: "moon.zzz")
                    .font(.headline)
                Spacer()
                Button {
                    activeSheet = .sleep
                } label: {
                    Label("记录睡眠", systemImage: "plus")
                }
                .buttonStyle(.bordered)
            }

            if todaySleepSessions.isEmpty {
                Text("今天还没有记录睡眠。晚上睡的、午睡、补觉都可以记。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            } else {
                let totalMinutes = SleepSessionAggregator.totalMinutes(todaySleepSessions)
                let daytimeMinutes = SleepSessionAggregator.daytimeMinutes(todaySleepSessions)
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
                    DashboardCard(title: "今天睡了多久", value: durationText(totalMinutes), footnote: "按醒来时间算到今天", systemImage: "clock", tint: .blue)
                    DashboardCard(title: "白天小睡", value: durationText(daytimeMinutes), footnote: "午睡、补觉和恢复性睡眠", systemImage: "sun.max", tint: .teal)
                }
                if let latest = SleepSessionAggregator.latest(todaySleepSessions) {
                    Text("最近一次睡眠：\((latest.endTime ?? latest.startTime).formatted(date: .omitted, time: .shortened)) · \(latest.sleepType) · \(durationText(latest.effectiveDurationMinutes ?? 0)) · 醒来精力 \(latest.wakeEnergy)/10")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemGroupedBackground))
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }

    private func durationText(_ minutes: Int) -> String {
        if minutes <= 0 { return "0分" }
        return "\(minutes / 60)h \(minutes % 60)m"
    }
}

private enum DashboardSheet: Identifiable {
    case checkIn
    case episode
    case medication
    case sleep
    case friction

    var id: String {
        switch self {
        case .checkIn:
            return "checkIn"
        case .episode:
            return "episode"
        case .medication:
            return "medication"
        case .sleep:
            return "sleep"
        case .friction:
            return "friction"
        }
    }
}

#Preview {
    NavigationStack {
        DashboardView {}
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self, SafetyCard.self, EmergencyInfoCard.self, ExportProfile.self], inMemory: true)
}
