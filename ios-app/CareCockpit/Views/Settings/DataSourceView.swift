import SwiftData
import SwiftUI

// MARK: - 数据源与权限中心（X2，契约 §2）
//
// 一个设置子页，集中管理睡眠数据来源：
// - 手动/自动导入占比
// - 睡眠接入开关（绑 AppSettings.healthDataConsent.sleep）+ 系统权限状态
// - 立即同步（手动触发一次导入）
// - 删除所有自动导入数据（带二次确认，不碰手录）
//
// 文案守医疗/隐私边界，明示「数据只存本机、不外传」。能力缺失时优雅降级（R12）。

struct DataSourceView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]

    @State private var viewModel = DataSourceViewModel()

    private var breakdown: DataSourceViewModel.SleepSourceBreakdown {
        DataSourceViewModel.SleepSourceBreakdown.make(from: sleepSessions)
    }

    var body: some View {
        Form {
            privacySection
            breakdownSection
            consentSection
            syncSection
            deleteSection
        }
        .navigationTitle("数据来源")
        .navigationBarTitleDisplayMode(.inline)
        .task { await viewModel.refreshStatus() }
        .alert("开启睡眠接入", isPresented: $viewModel.isShowingConsentExplanation) {
            Button("取消", role: .cancel) { viewModel.cancelEnableSleepConsent() }
            Button("继续") {
                Task { await viewModel.confirmEnableSleepConsent(settings: ensureSettings(), context: modelContext) }
            }
        } message: {
            Text(Self.consentExplanation)
        }
        .alert("删除所有导入的睡眠数据？", isPresented: $viewModel.isShowingDeleteConfirmation) {
            Button("取消", role: .cancel) {}
            Button("删除", role: .destructive) {
                viewModel.deleteAllImportedData(sessions: sleepSessions, context: modelContext)
            }
        } message: {
            Text("只会删掉从系统健康导入的睡眠数据，你手动记的睡眠不受影响。删了可以再次同步导回来。")
        }
        .alert(item: $viewModel.resultMessage) { message in
            Alert(title: Text(message.text), dismissButton: .default(Text("知道了")))
        }
    }

    // MARK: 隐私说明

    private var privacySection: some View {
        Section {
            Text(AppConstants.healthImportPrivacyNote)
                .font(.callout)
                .foregroundStyle(.secondary)
        } header: {
            Text("隐私")
        }
    }

    // MARK: 来源占比

    @ViewBuilder
    private var breakdownSection: some View {
        Section {
            if breakdown.total == 0 {
                Text("还没有睡眠记录。手动记一笔，或开启睡眠接入后同步导入。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            } else {
                LabeledContent("手动记录", value: "\(breakdown.manualCount) 条")
                LabeledContent("自动导入", value: "\(breakdown.importedCount) 条")
                SourceShareBar(fraction: breakdown.importedFraction)
                Text("自动导入约占 \(Int((breakdown.importedFraction * 100).rounded()))%。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        } header: {
            Text("睡眠数据来源")
        }
    }

    // MARK: 接入开关 + 权限状态

    private var consentSection: some View {
        Section {
            Toggle("从系统健康读取睡眠", isOn: Binding(
                get: { settings.first?.healthDataConsent.sleep ?? false },
                set: { viewModel.onToggleSleepConsent(to: $0, settings: ensureSettings(), context: modelContext) }
            ))
            .disabled(viewModel.isRequestingAuthorization)

            LabeledContent("系统授权状态", value: viewModel.authStatusText)

            if !viewModel.isHealthAvailable {
                Text("这台设备暂时读不到系统里的睡眠数据，你仍然可以手动记录睡眠。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        } header: {
            Text("睡眠接入")
        } footer: {
            Text("开启后，App 只会读取系统里的睡眠数据并存到本机，绝不写回健康库，也不会上传到任何地方。随时可以关掉。")
        }
    }

    // MARK: 立即同步

    private var syncSection: some View {
        Section {
            Button {
                Task { await viewModel.syncNow(existingSessions: sleepSessions, context: modelContext) }
            } label: {
                HStack {
                    Label("立即同步", systemImage: "arrow.triangle.2.circlepath")
                    if viewModel.isSyncing {
                        Spacer()
                        ProgressView()
                    }
                }
            }
            .disabled(viewModel.isSyncing || !(settings.first?.healthDataConsent.sleep ?? false))

            Text("手动拉取一次系统里的新睡眠数据。和已有记录重叠时，以你手动记的为准。")
                .font(.footnote)
                .foregroundStyle(.secondary)
        } header: {
            Text("同步")
        }
    }

    // MARK: 删除导入数据

    private var deleteSection: some View {
        Section {
            Button(role: .destructive) {
                viewModel.isShowingDeleteConfirmation = true
            } label: {
                Label("删除所有导入的睡眠数据", systemImage: "trash")
            }
            .disabled(breakdown.importedCount == 0)

            Text("只删除自动导入的睡眠数据，手动记录始终保留。")
                .font(.footnote)
                .foregroundStyle(.secondary)
        } header: {
            Text("管理导入数据")
        }
    }

    // MARK: 工具

    // 同意流第 2 步的「一屏说明」文案（读什么/存哪/不外传/可随时关）。
    static let consentExplanation =
        "开启后，App 会从系统健康读取你的睡眠时间段，自动整理成睡眠记录。\n\n这些数据只存在你这台设备上，不会写回健康库，也不会联网上传。你可以随时关闭，或在这里删掉已导入的数据。"

    // 取或建唯一的 AppSettings（对应其他设置页的 ensureSettings）。
    @discardableResult
    private func ensureSettings() -> AppSettings {
        if let current = settings.first {
            return current
        }
        let created = AppSettings(hasAcceptedDisclaimer: true)
        modelContext.insert(created)
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("创建设置失败: \(error.localizedDescription)")
        }
        return created
    }
}

// MARK: - 来源占比条

// 一条横向占比条：填充部分表示自动导入占比，剩余表示手动。纯展示，无障碍合并为一句描述。
private struct SourceShareBar: View {
    let fraction: Double

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .leading) {
                Capsule()
                    .fill(Color.secondary.opacity(0.2))
                Capsule()
                    .fill(Color.accentColor)
                    .frame(width: geometry.size.width * max(0, min(1, fraction)))
            }
        }
        .frame(height: 8)
        .padding(.vertical, 4)
        .accessibilityElement()
        .accessibilityLabel("自动导入占比")
        .accessibilityValue("\(Int((fraction * 100).rounded()))%")
    }
}

#Preview {
    NavigationStack {
        DataSourceView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
