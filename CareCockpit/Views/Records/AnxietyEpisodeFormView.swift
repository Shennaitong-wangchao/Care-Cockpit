import SwiftData
import SwiftUI

struct AnxietyEpisodeFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    @State private var startTime = Date()
    @State private var hasEndTime = false
    @State private var endTime = Date()
    @State private var intensity = 5
    @State private var selectedSymptoms: Set<String> = []
    @State private var selectedTriggers: Set<String> = []
    @State private var selectedCopingActions: Set<String> = []
    @State private var medicationTaken = false
    @State private var note = ""

    private let symptomOptions = ["心慌", "胸闷", "手抖", "头晕", "想哭", "害怕", "失控感", "呼吸急促", "胃不舒服", "其他"]
    private let triggerOptions = ["学习", "家庭", "身体不适", "睡眠不足", "人际关系", "任务太大", "药物相关", "不明原因", "其他"]
    private let copingOptions = ["睡觉", "呼吸练习", "喝水", "找家人", "找医生/咨询师", "服药", "出门短距离走走", "暂停学习", "其他"]

    var body: some View {
        Form {
            Section {
                Text("只记录发生了什么，不需要把原因说清楚。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("时间") {
                DatePicker("开始时间", selection: $startTime)
                Toggle("记录结束时间", isOn: $hasEndTime)
                if hasEndTime {
                    DatePicker("结束时间", selection: $endTime)
                }
            }

            Section("强度") {
                ScorePickerView("焦虑强度", score: $intensity, caption: "0 很低，10 很强")
            }

            Section("症状") {
                MultiSelectChipGroup(options: symptomOptions, selected: $selectedSymptoms)
            }

            Section("触发因素") {
                MultiSelectChipGroup(options: triggerOptions, selected: $selectedTriggers)
            }

            Section("缓解方式") {
                MultiSelectChipGroup(options: copingOptions, selected: $selectedCopingActions)
                Toggle("这次有按医嘱服药记录", isOn: $medicationTaken)
            }

            Section("备注") {
                TextEditor(text: $note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if note.isEmpty {
                            Text("可选：补充环境、持续时间或身体感受")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle("记录焦虑发作")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("取消") {
                    dismiss()
                }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") {
                    save()
                }
            }
        }
    }

    private func save() {
        let episode = AnxietyEpisode(
            startTime: startTime,
            endTime: hasEndTime ? endTime : nil,
            intensity: intensity,
            symptoms: selectedSymptoms.sorted(),
            triggers: selectedTriggers.sorted(),
            copingActions: selectedCopingActions.sorted(),
            medicationTaken: medicationTaken,
            note: note.trimmingCharacters(in: .whitespacesAndNewlines)
        )
        modelContext.insert(episode)
        try? modelContext.save()
        dismiss()
    }
}

#Preview {
    NavigationStack {
        AnxietyEpisodeFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, AppSettings.self], inMemory: true)
}

