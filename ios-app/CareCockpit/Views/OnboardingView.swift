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
                    title: "用来做什么",
                    message: "帮你记录每天的焦虑、睡眠、用药和状态起伏，复诊前一键整理成清晰的备忘，方便和医生沟通。"
                )

                OnboardingPage(
                    systemImage: "stethoscope",
                    title: "不能替代医生",
                    message: "这里的记录只供你和医生参考，不能用来自己诊断病情或调整用药。"
                )

                OnboardingPage(
                    systemImage: "lock.shield",
                    title: "数据主权在你",
                    message: "默认不联网、不上传、不统计，所有记录都存在你这台设备上。健康数据可选接入、默认关闭，导入后同样只存本机、随时可删。"
                )

                OnboardingPage(
                    systemImage: "exclamationmark.shield",
                    title: "紧急情况",
                    message: "如果出现呼吸困难、意识混乱、叫不醒、胸痛明显、强烈自伤冲动等情况，请马上联系家人、医生或拨打急救电话。"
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
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("保存免责声明接受状态失败: \(error.localizedDescription)")
        }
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
        .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
