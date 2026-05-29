import SwiftData
import SwiftUI

struct DashboardView: View {
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]
    let openReport: () -> Void

    @State private var activeSheet: DashboardSheet?

    private var todayCheckIn: DailyCheckIn? {
        checkIns.first { Calendar.current.isDateInToday($0.date) }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                Text("先记录事实，不审判自己。")
                    .font(.callout)
                    .foregroundStyle(.secondary)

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
    }

    private func todaySummary(_ checkIn: DailyCheckIn) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
            DashboardCard(
                title: "今日焦虑",
                value: "\(checkIn.anxietyScore)/10",
                footnote: "只是一条状态记录。",
                systemImage: "waveform.path.ecg",
                tint: .orange
            )
            DashboardCard(
                title: "今日精力",
                value: "\(checkIn.energyScore)/10",
                footnote: "恢复也是进度的一部分。",
                systemImage: "battery.75percent",
                tint: .green
            )
            DashboardCard(
                title: "睡眠时长",
                value: String(format: "%.1f h", checkIn.sleepHours),
                footnote: "睡眠质量 \(checkIn.sleepQuality)/10",
                systemImage: "moon.zzz",
                tint: .blue
            )
            DashboardCard(
                title: "启动困难",
                value: "\(checkIn.startupDifficulty)/10",
                footnote: "先拆到最小动作。",
                systemImage: "figure.walk.motion",
                tint: .purple
            )
        }
    }

    @ViewBuilder
    private func guidance(for checkIn: DailyCheckIn) -> some View {
        VStack(spacing: 10) {
            if checkIn.anxietyScore >= 7 {
                SafetyBanner(text: "今天焦虑负载偏高，先降低任务难度。", style: .notice)
            }
            if checkIn.energyScore <= 3 {
                SafetyBanner(text: "今天精力偏低，优先恢复，不要用自责硬推。", style: .calm)
            }
            if checkIn.startupDifficulty >= 7 {
                SafetyBanner(text: "启动困难不等于你差劲，先拆到最小动作。", style: .notice)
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
        let calendar = Calendar.current
        let now = Date()
        return sleepSessions.filter { calendar.isDateInToday($0.startTime) && $0.startTime <= now }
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
                Text("今天还没有睡眠片段记录。夜间睡眠、午睡和补觉都可以记在这里。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            } else {
                let totalMinutes = todaySleepSessions.compactMap(\.effectiveDurationMinutes).reduce(0, +)
                let daytimeMinutes = todaySleepSessions
                    .filter { SleepSessionOptions.isDaytimeSleepType($0.sleepType) }
                    .compactMap(\.effectiveDurationMinutes)
                    .reduce(0, +)
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 10)], spacing: 10) {
                    DashboardCard(title: "今日睡眠总时长", value: durationText(totalMinutes), footnote: "统计今天 0:00 到现在", systemImage: "clock", tint: .blue)
                    DashboardCard(title: "今日白天睡眠", value: durationText(daytimeMinutes), footnote: "午睡、补觉和恢复性睡眠", systemImage: "sun.max", tint: .teal)
                }
                if let latest = todaySleepSessions.sorted(by: { ($0.endTime ?? $0.startTime) > ($1.endTime ?? $1.startTime) }).first {
                    Text("最近一次睡眠：\((latest.endTime ?? latest.startTime).formatted(date: .omitted, time: .shortened)) · \(latest.sleepType) · \(durationText(latest.effectiveDurationMinutes ?? 0)) · 醒后精力 \(latest.wakeEnergy)/10")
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
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
