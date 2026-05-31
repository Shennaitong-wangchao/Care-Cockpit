import SwiftData
import SwiftUI

// MARK: - 语音速记入口与草稿预览 UI（A3 / 契约 WS-4.2）
//
// 流程：按住「按住说话」→ 设备端转写 → 草稿预览（可改类型、看预填）→ 确认才落库。
// 能力缺失/被拒：展示一句话引导 + 「改用手动记录」出口，绝不空屏、不崩（R12）。
//
// 注入：默认 NoopVoiceTranscriber（降级），App 实际运行时由调用方注入 SpeechVoiceTranscriber。
struct VoiceCaptureView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext
    @State private var viewModel: VoiceCaptureViewModel

    /// 用户选择「改用手动记录」时的回调（由上层导航到对应表单，可选）。
    private let onManualFallback: (() -> Void)?

    init(transcriber: VoiceTranscribing = NoopVoiceTranscriber(), onManualFallback: (() -> Void)? = nil) {
        _viewModel = State(initialValue: VoiceCaptureViewModel(transcriber: transcriber))
        self.onManualFallback = onManualFallback
    }

    var body: some View {
        Form {
            Section {
                Text("按住下面的按钮说话，松手后我帮你转成文字草稿。你确认后才会保存，先随便说。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if let message = viewModel.resultMessage {
                Section {
                    Text(message.text)
                        .foregroundStyle(message.kind == .error ? .red : .secondary)
                }
            }

            switch viewModel.phase {
            case .idle, .recording:
                captureSection
            case .previewing:
                if let draft = viewModel.draft {
                    draftPreviewSection(draft)
                }
            case .unavailable, .denied:
                fallbackSection
            }
        }
        .navigationTitle("语音速记")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("关闭") { dismiss() }
            }
        }
        .onAppear { viewModel.refreshAvailability() }
    }

    // MARK: 录音区

    private var captureSection: some View {
        Section {
            VStack(spacing: 12) {
                Image(systemName: viewModel.phase == .recording ? "waveform" : "mic.fill")
                    .font(.system(size: 40))
                    .foregroundStyle(Color.accentColor)
                    .symbolEffect(.pulse, isActive: viewModel.phase == .recording)
                    .accessibilityHidden(true)

                Text(viewModel.phase == .recording ? "正在听…松手结束" : "按住说话")
                    .font(.headline)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 20)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { _ in
                        if viewModel.phase == .idle {
                            Task { await viewModel.startRecording() }
                        }
                    }
                    .onEnded { _ in
                        viewModel.stopRecording()
                    }
            )
            .accessibilityLabel("按住说话")
            .accessibilityHint("按住录音，松手结束并生成文字草稿")
        }
    }

    // MARK: 降级区（不支持/被拒）

    private var fallbackSection: some View {
        Section {
            Text(viewModel.phase == .denied
                 ? "没有语音权限。你可以去系统设置开启，或者直接手动记录。"
                 : "这台设备暂不支持离线语音速记。手动记录一样好用。")
                .foregroundStyle(.secondary)

            Button("改用手动记录") {
                onManualFallback?()
                dismiss()
            }
        }
    }

    // MARK: 草稿预览区

    private func draftPreviewSection(_ draft: VoiceDraft) -> some View {
        Group {
            Section("听到的内容") {
                Text(draft.transcript.isEmpty ? "（没识别到内容）" : draft.transcript)
                    .font(.body)
            }

            Section {
                if draft.isLowConfidence {
                    Text("不太确定是哪类记录，帮我选一下：")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                Picker("记录类型", selection: Binding(
                    get: { viewModel.draft?.recordType ?? .unknown },
                    set: { viewModel.updateRecordType($0) }
                )) {
                    ForEach(VoiceRecordType.selectableCases) { type in
                        Label(type.displayName, systemImage: type.systemImage).tag(type)
                    }
                }
            } header: {
                Text("记成哪类")
            } footer: {
                Text("保存后会落成一条草稿记录，细节可以随时回去补。")
            }

            // 预填字段只读预览（用户确认的是「类型 + 这段文字进备注」，细节进表单再改）。
            if draft.prefill.intensity != nil || !draft.prefill.symptoms.isEmpty || draft.prefill.medicineName != nil {
                Section("帮你预填了") {
                    if let intensity = draft.prefill.intensity {
                        LabeledContent("强度/评分", value: "\(intensity)")
                    }
                    if !draft.prefill.symptoms.isEmpty {
                        LabeledContent("症状", value: draft.prefill.symptoms.joined(separator: "、"))
                    }
                    if let name = draft.prefill.medicineName {
                        LabeledContent("药名", value: name)
                    }
                }
            }

            Section {
                Button("确认保存") {
                    if viewModel.confirmAndSave(into: modelContext) {
                        dismiss()
                    }
                }
                .disabled((viewModel.draft?.recordType ?? .unknown) == .unknown)

                Button("重说一次", role: .cancel) {
                    viewModel.discardDraft()
                }
            }
        }
    }
}

#Preview {
    NavigationStack {
        VoiceCaptureView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
