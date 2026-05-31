import SwiftData
import SwiftUI

struct StudyFrictionFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    @State private var viewModel: StudyFrictionFormViewModel

    private let subjectOptions = ["未填写", "数学", "物理", "化学", "生物", "语文", "英语", "其他"]
    private let frictionOptions = ["不知道学什么", "任务太大", "题太难", "害怕落后", "身体困", "情绪堵住", "桌面太乱", "药后乏力", "手机分心", "其他"]
    private let minimumStepOptions = ["只打开书", "只写标题", "只做一道选择题", "只整理明天计划", "只休息不判罪"]

    init(existingLog: StudyFrictionLog? = nil, recentLogs: [StudyFrictionLog] = []) {
        _viewModel = State(initialValue: StudyFrictionFormViewModel(existingLog: existingLog, recentLogs: recentLogs))
    }

    var body: some View {
        Form {
            Section {
                Text("先把下一步变小，小到身体愿意动一下。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if let error = viewModel.saveError {
                Section {
                    Text("保存失败：\\(error.localizedDescription)")
                        .foregroundStyle(.red)
                }
            }

            if !viewModel.validationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: viewModel.validationMessages)
                }
            }

            Section("任务") {
                DatePicker("时间", selection: $viewModel.time)
                Picker("科目", selection: $viewModel.subject) {
                    ForEach(subjectOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
                TextField("原本想做的任务", text: $viewModel.plannedTask, axis: .vertical)
                    .lineLimit(1...3)
            }

            Section("卡住的位置") {
                MultiSelectChipGroup(options: frictionOptions, selected: $viewModel.selectedFrictionTypes)
            }

            Section("最小下一步") {
                Picker("最小下一步", selection: $viewModel.minimumNextStep) {
                    ForEach(minimumStepOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
                Toggle("完成了这个最小步", isOn: $viewModel.completedMinimumStep)
            }

            Section("备注") {
                TextEditor(text: $viewModel.note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if viewModel.note.isEmpty {
                            Text("可选：当时的环境、身体或情绪")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(viewModel.isNew ? "新增启动困难" : "编辑启动困难")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("取消") {
                    dismiss()
                }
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
}

#Preview {
    NavigationStack {
        StudyFrictionFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
