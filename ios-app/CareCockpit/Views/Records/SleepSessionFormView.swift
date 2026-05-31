import SwiftData
import SwiftUI

struct SleepSessionFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    @State private var viewModel: SleepSessionFormViewModel

    init(existingSession: SleepSession? = nil, presetType: String? = nil) {
        _viewModel = State(initialValue: SleepSessionFormViewModel(existingSession: existingSession, presetType: presetType))
    }

    var body: some View {
        Form {
            Section {
                Text("睡眠记录只供观察和复诊沟通参考，不是医学判断。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if let error = viewModel.saveError {
                Section {
                    Text("保存失败：\\(error.localizedDescription)")
                        .foregroundStyle(.red)
                }
            }

            if !viewModel.displayedValidationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: viewModel.displayedValidationMessages)
                }
            }

            Section("快捷类型") {
                HStack {
                    quickTypeButton(title: "记录一次午睡", type: "午睡")
                    quickTypeButton(title: "记录一次白天补觉", type: "白天补觉")
                    quickTypeButton(title: "记录一次药后睡眠", type: "药后睡眠", relatedMedication: true)
                }
            }

            Section("时间与类型") {
                DatePicker("开始时间", selection: $viewModel.startTime)
                Toggle("记录结束时间", isOn: $viewModel.hasEndTime)
                if viewModel.hasEndTime {
                    DatePicker("结束时间", selection: $viewModel.endTime)
                }
                Picker("睡眠类型", selection: $viewModel.sleepType) {
                    ForEach(SleepSessionOptions.sleepTypes, id: \.self) { type in
                        Text(type).tag(type)
                    }
                }
            }

            Section("评分") {
                ScorePickerView("睡眠质量", score: $viewModel.sleepQuality, caption: "0 很差，10 很好")
                ScorePickerView("醒后精力", score: $viewModel.wakeEnergy, caption: "0 很低，10 很足")
                ScorePickerView("醒后情绪", score: $viewModel.wakeMood, caption: "0 很低，10 很好")
            }

            Section("状态") {
                MultiSelectChipGroup(title: "入睡前状态", options: SleepSessionOptions.preSleepStates, selected: $viewModel.preSleepState)
                MultiSelectChipGroup(title: "醒来后状态", options: SleepSessionOptions.afterWakeStates, selected: $viewModel.afterWakeState)
            }

            Section("关联") {
                Toggle("是否与用药相关", isOn: $viewModel.relatedMedication)
                Toggle("是否与焦虑相关", isOn: $viewModel.relatedAnxiety)
                Toggle("是否与身体不适相关", isOn: $viewModel.relatedIllness)
            }

            Section("备注") {
                TextEditor(text: $viewModel.note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if viewModel.note.isEmpty {
                            Text("可选：睡前状态、醒后感受、环境等")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(viewModel.isNew ? "新增睡眠记录" : "编辑睡眠记录")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("取消") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") {
                    if viewModel.save(into: modelContext) {
                        dismiss()
                    }
                }
            }
        }
    }

    private func quickTypeButton(title: String, type: String, relatedMedication: Bool = false) -> some View {
        Button(title) {
            viewModel.sleepType = type
            if relatedMedication {
                viewModel.relatedMedication = true
            }
        }
        .buttonStyle(.bordered)
        .font(.footnote)
    }
}

#Preview {
    NavigationStack {
        SleepSessionFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
