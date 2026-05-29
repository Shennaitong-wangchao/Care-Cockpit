import SwiftData
import SwiftUI

struct AnxietyEpisodeFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    private let existingEpisode: AnxietyEpisode?

    @State private var startTime: Date
    @State private var hasEndTime: Bool
    @State private var endTime: Date
    @State private var intensity: Int
    @State private var selectedSymptoms: Set<String>
    @State private var selectedTriggers: Set<String>
    @State private var selectedCopingActions: Set<String>
    @State private var medicationTaken: Bool
    @State private var note: String
    @State private var validationMessages: [ValidationMessage] = []

    private let symptomOptions = ["心慌", "胸闷", "手抖", "头晕", "想哭", "害怕", "失控感", "呼吸急促", "胃不舒服", "其他"]
    private let triggerOptions = ["学习", "家庭", "身体不适", "睡眠不足", "人际关系", "任务太大", "药物相关", "不明原因", "其他"]
    private let copingOptions = ["睡觉", "呼吸练习", "喝水", "找家人", "找医生/咨询师", "服药", "出门短距离走走", "暂停学习", "其他"]

    init(existingEpisode: AnxietyEpisode? = nil) {
        self.existingEpisode = existingEpisode
        _startTime = State(initialValue: existingEpisode?.startTime ?? Date())
        _hasEndTime = State(initialValue: existingEpisode?.endTime != nil)
        _endTime = State(initialValue: existingEpisode?.endTime ?? Date())
        _intensity = State(initialValue: existingEpisode?.intensity ?? 5)
        _selectedSymptoms = State(initialValue: Set(existingEpisode?.symptoms ?? []))
        _selectedTriggers = State(initialValue: Set(existingEpisode?.triggers ?? []))
        _selectedCopingActions = State(initialValue: Set(existingEpisode?.copingActions ?? []))
        _medicationTaken = State(initialValue: existingEpisode?.medicationTaken ?? false)
        _note = State(initialValue: existingEpisode?.note ?? "")
    }

    var body: some View {
        Form {
            Section {
                Text("只记录发生了什么，不需要把原因说清楚。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if !displayedValidationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: displayedValidationMessages)
                }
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
        .navigationTitle(existingEpisode == nil ? "新增焦虑发作" : "编辑焦虑发作")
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
        validationMessages = AnxietyEpisodeValidator.validate(
            startTime: startTime,
            endTime: hasEndTime ? endTime : nil,
            intensity: intensity,
            symptoms: selectedSymptoms,
            triggers: selectedTriggers,
            copingActions: selectedCopingActions
        )
        guard !validationMessages.hasErrors else { return }

        let now = Date()
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingEpisode {
            existingEpisode.startTime = startTime
            existingEpisode.endTime = hasEndTime ? endTime : nil
            existingEpisode.intensity = intensity
            existingEpisode.symptoms = selectedSymptoms.sorted()
            existingEpisode.triggers = selectedTriggers.sorted()
            existingEpisode.copingActions = selectedCopingActions.sorted()
            existingEpisode.medicationTaken = medicationTaken
            existingEpisode.note = trimmedNote
            existingEpisode.updatedAt = now
        } else {
            let episode = AnxietyEpisode(
                startTime: startTime,
                endTime: hasEndTime ? endTime : nil,
                intensity: intensity,
                symptoms: selectedSymptoms.sorted(),
                triggers: selectedTriggers.sorted(),
                copingActions: selectedCopingActions.sorted(),
                medicationTaken: medicationTaken,
                note: trimmedNote,
                createdAt: now,
                updatedAt: now
            )
            modelContext.insert(episode)
        }

        try? modelContext.save()
        dismiss()
    }

    private var displayedValidationMessages: [ValidationMessage] {
        let liveMessages = AnxietyEpisodeValidator.validate(
            startTime: startTime,
            endTime: hasEndTime ? endTime : nil,
            intensity: intensity,
            symptoms: selectedSymptoms,
            triggers: selectedTriggers,
            copingActions: selectedCopingActions
        ).filter { $0.severity == .warning }
        return validationMessages + liveMessages.filter { warning in
            !validationMessages.contains(where: { $0.text == warning.text })
        }
    }
}

#Preview {
    NavigationStack {
        AnxietyEpisodeFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
