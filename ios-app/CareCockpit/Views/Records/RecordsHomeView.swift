import SwiftData
import SwiftUI

struct RecordsHomeView: View {
    @Environment(\.modelContext) private var modelContext
    // 一键补录的轻量反馈：记完提示一句，告诉用户「先记下了，事后能补细节」。
    @State private var quickRecordMessage: String?
    @State private var quickRecordFailed = false

    var body: some View {
        List {
            Section {
                Text("这条记录是给复查用的，不是给自己定罪。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            // A7 事后补录：难受时只点一下，先落一笔最小合法记录，事后在对应列表里编辑补细节。
            Section {
                Text("难受时先点一下，记下「发生了」，细节晚点再补。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                quickRecordButton(title: "一键记一次发作", icon: "bolt.heart") {
                    try QuickRecordService.quickSaveAnxietyEpisode(into: modelContext)
                }
                quickRecordButton(title: "一键记一次用药", icon: "pills.circle") {
                    try QuickRecordService.quickSaveMedicationLog(into: modelContext)
                }
                quickRecordButton(title: "一键记今日状态", icon: "calendar.badge.checkmark") {
                    try QuickRecordService.quickSaveDailyCheckIn(into: modelContext)
                }
                if let quickRecordMessage {
                    Text(quickRecordMessage)
                        .font(.footnote)
                        .foregroundStyle(quickRecordFailed ? .red : .secondary)
                }
            } header: {
                Text("快速补录")
            }

            // 语音速记入口（A3）：设备端转写，不走云；不支持/未授权时进入页面内降级引导。
            Section {
                NavigationLink {
                    VoiceCaptureView(transcriber: makeVoiceTranscriber())
                } label: {
                    recordRow(title: "语音速记", subtitle: "按住说话，松手转文字，确认后才保存", icon: "mic.fill")
                }
            }

            Section {
                NavigationLink {
                    AnxietyEpisodeListView()
                } label: {
                    recordRow(title: "焦虑/惊恐发作记录", subtitle: "快速点选症状、触发因素和缓解方式", icon: "waveform.path.ecg")
                }

                NavigationLink {
                    MedicationLogListView()
                } label: {
                    recordRow(title: "用药记录", subtitle: "只记录吃了什么，不替你做决定", icon: "pills")
                }

                NavigationLink {
                    DailyCheckInListView()
                } label: {
                    recordRow(title: "每日状态", subtitle: "焦虑、精力、睡眠和启动困难", icon: "calendar")
                }

                NavigationLink {
                    SleepSessionListView()
                } label: {
                    recordRow(title: "睡眠记录", subtitle: "夜间睡眠、午睡、药后和补觉", icon: "moon.zzz")
                }

                NavigationLink {
                    StudyFrictionListView()
                } label: {
                    recordRow(title: "启动困难", subtitle: "卡住的时候，拆成最小的一步", icon: "rectangle.and.pencil.and.ellipsis")
                }
            }
        }
        .navigationTitle("记录")
    }

    /// 构造语音转写实现：能用设备端就用真实实现，否则降级 Noop（守 R1/R12）。
    /// 在 MainActor 上构造，与 SpeechVoiceTranscriber 的 @MainActor 约束一致。
    @MainActor
    private func makeVoiceTranscriber() -> VoiceTranscribing {
        let speech = SpeechVoiceTranscriber()
        return speech.isAvailable() ? speech : NoopVoiceTranscriber()
    }

    // A7 一键补录按钮：执行最小记录落库，成功/失败都给一句轻量反馈，不弹窗打断。
    private func quickRecordButton(title: String, icon: String, action: @escaping () throws -> Void) -> some View {
        Button {
            do {
                try action()
                quickRecordFailed = false
                quickRecordMessage = "已记下，去对应列表可以补充细节。"
            } catch {
                quickRecordFailed = true
                quickRecordMessage = "没记成，请稍后再试一次。"
            }
        } label: {
            Label(title, systemImage: icon)
        }
    }

    private func recordRow(title: String, subtitle: String, icon: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(Color.accentColor)
                .frame(width: 28)
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.headline)
                Text(subtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 6)
    }
}

#Preview {
    NavigationStack {
        RecordsHomeView()
    }
}
