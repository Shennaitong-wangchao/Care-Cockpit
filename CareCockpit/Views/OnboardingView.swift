import SwiftData
import SwiftUI

struct OnboardingView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]

    var body: some View {
        VStack(spacing: 0) {
            TabView {
                OnboardingPage(
                    systemImage: "heart.text.square",
                    title: "这是什么",
                    message: "Care Cockpit 是一个个人状态记录工具，帮助你记录焦虑、睡眠、用药和学习启动困难，并整理复查包。"
                )

                OnboardingPage(
                    systemImage: "stethoscope",
                    title: "这不是什么",
                    message: "它不是医疗诊断工具，不替代医生，不提供用药调整建议。"
                )

                OnboardingPage(
                    systemImage: "exclamationmark.shield",
                    title: "安全底线",
                    message: "如出现呼吸困难、意识混乱、叫不醒、胸痛明显、强烈自伤冲动等情况，请立即联系家人、医生或急救。"
                )
            }
            .tabViewStyle(.page)

            Button {
                acceptDisclaimer()
            } label: {
                Text("我理解并开始使用")
                    .font(.headline)
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .padding()
        }
        .background(Color(uiColor: .systemGroupedBackground))
    }

    private func acceptDisclaimer() {
        let current = settings.first ?? AppSettings()
        if settings.isEmpty {
            modelContext.insert(current)
        }
        current.hasAcceptedDisclaimer = true
        current.updatedAt = Date()
        try? modelContext.save()
    }
}

private struct OnboardingPage: View {
    let systemImage: String
    let title: String
    let message: String

    var body: some View {
        VStack(spacing: 22) {
            Image(systemName: systemImage)
                .font(.system(size: 54, weight: .regular))
                .foregroundStyle(Color.accentColor)
                .accessibilityHidden(true)

            Text(title)
                .font(.largeTitle.bold())
                .multilineTextAlignment(.center)

            Text(message)
                .font(.body)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 28)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding()
    }
}

#Preview {
    OnboardingView()
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
