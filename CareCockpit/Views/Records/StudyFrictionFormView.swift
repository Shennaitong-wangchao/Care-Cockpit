import SwiftData
import SwiftUI

struct StudyFrictionFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    private let existingLog: StudyFrictionLog?

    @State private var time: Date
    @State private var subject: String
    @State private var plannedTask: String
    @State private var selectedFrictionTypes: Set<String>
    @State private var minimumNextStep: String
    @State private var completedMinimumStep: Bool
    @State private var note: String
    @State private var validationMessages: [ValidationMessage] = []

    private let subjectOptions = ["未填写", "数学", "物理", "化学", "生物", "语文", "英语", "其他"]
    private let frictionOptions = ["不知道学什么", "任务太大", "题太难", "害怕落后", "身体困", "情绪堵住", "桌面太乱", "药后乏力", "手机分心", "其他"]
    private let minimumStepOptions = ["只打开书", "只写标题", "只做一道选择题", "只整理明天计划", "只休息不判罪"]

    init(existingLog: StudyFrictionLog? = nil) {
        self.existingLog = existingLog
        _time = State(initialValue: existingLog?.time ?? Date())
        _subject = State(initialValue: existingLog?.subject ?? "未填写")
        _plannedTask = State(initialValue: existingLog?.plannedTask ?? "")
        _selectedFrictionTypes = State(initialValue: Set(existingLog?.frictionTypes ?? []))
        _minimumNextStep = State(initialValue: existingLog?.minimumNextStep ?? "只打开书")
        _completedMinimumStep = State(initialValue: existingLog?.completedMinimumStep ?? false)
        _note = State(initialValue: existingLog?.note ?? "")
    }

    var body: some View {
        Form {
            Section {
                Text("先把下一步变小，小到身体愿意动一下。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if !validationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: validationMessages)
                }
            }

            Section("任务") {
                DatePicker("时间", selection: $time)
                Picker("科目", selection: $subject) {
                    ForEach(subjectOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
                TextField("原本想做的任务", text: $plannedTask, axis: .vertical)
                    .lineLimit(1...3)
            }

            Section("卡住的位置") {
                MultiSelectChipGroup(options: frictionOptions, selected: $selectedFrictionTypes)
            }

            Section("最小下一步") {
                Picker("最小下一步", selection: $minimumNextStep) {
                    ForEach(minimumStepOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
                Toggle("完成了这个最小步", isOn: $completedMinimumStep)
            }

            Section("备注") {
                TextEditor(text: $note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if note.isEmpty {
                            Text("可选：当时的环境、身体或情绪")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(existingLog == nil ? "新增启动困难" : "编辑启动困难")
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
        validationMessages = StudyFrictionValidator.validate(
            plannedTask: plannedTask,
            minimumNextStep: minimumNextStep
        )
        guard !validationMessages.hasErrors else { return }

        let now = Date()
        let trimmedTask = plannedTask.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedSubject = subject == "未填写" ? nil : subject
        let normalizedTask = trimmedTask.isEmpty ? "未填写" : trimmedTask
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingLog {
            existingLog.time = time
            existingLog.subject = normalizedSubject
            existingLog.plannedTask = normalizedTask
            existingLog.frictionTypes = selectedFrictionTypes.sorted()
            existingLog.minimumNextStep = minimumNextStep
            existingLog.completedMinimumStep = completedMinimumStep
            existingLog.note = trimmedNote
            existingLog.updatedAt = now
        } else {
            let log = StudyFrictionLog(
                time: time,
                subject: normalizedSubject,
                plannedTask: normalizedTask,
                frictionTypes: selectedFrictionTypes.sorted(),
                minimumNextStep: minimumNextStep,
                completedMinimumStep: completedMinimumStep,
                note: trimmedNote,
                createdAt: now,
                updatedAt: now
            )
            modelContext.insert(log)
        }

        try? modelContext.save()
        dismiss()
    }
}

#Preview {
    NavigationStack {
        StudyFrictionFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
