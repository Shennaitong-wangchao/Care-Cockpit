import SwiftData
import SwiftUI

struct SleepSessionListView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sessions: [SleepSession]
    @State private var showingForm = false

    var body: some View {
        List {
            Section {
                Text("白天睡觉也算恢复，不是失败。先记录事实，不评价自己。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if sessions.isEmpty {
                EmptyStateView(
                    systemImage: "moon.zzz",
                    title: "暂无睡眠记录",
                    message: "夜间睡眠、午睡、药后睡眠和补觉都可以记在这里。"
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(sessions, id: \.id) { session in
                    NavigationLink {
                        SleepSessionDetailView(session: session)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(session.startTime.formatted(date: .abbreviated, time: .shortened))
                                .font(.headline)
                            Text("\(session.sleepType) · \(durationText(session)) · 醒来精力 \(session.wakeEnergy)/10")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .onDelete(perform: delete)
            }
        }
        .navigationTitle("睡眠记录")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showingForm = true
                } label: {
                    Label("新增", systemImage: "plus")
                }
            }
        }
        .sheet(isPresented: $showingForm) {
            NavigationStack {
                SleepSessionFormView()
            }
        }
    }

    private func durationText(_ session: SleepSession) -> String {
        guard let minutes = session.effectiveDurationMinutes else { return "未记录时长" }
        return "\(minutes / 60)小时\(minutes % 60)分"
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(sessions[index])
        }
        try? modelContext.save()
    }
}

private struct SleepSessionDetailView: View {
    let session: SleepSession
    @State private var showingEditForm = false

    var body: some View {
        Form {
            Section {
                Text("睡眠记录只供观察和复诊沟通参考，不是医学判断。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("时间") {
                LabeledContent("开始", value: session.startTime.formatted(date: .abbreviated, time: .shortened))
                if let endTime = session.endTime {
                    LabeledContent("结束", value: endTime.formatted(date: .abbreviated, time: .shortened))
                }
                LabeledContent("时长", value: durationText(session))
                LabeledContent("类型", value: session.sleepType)
            }

            Section("醒后状态") {
                LabeledContent("睡眠质量", value: "\(session.sleepQuality)/10")
                LabeledContent("醒来精力", value: "\(session.wakeEnergy)/10")
                LabeledContent("醒来情绪", value: "\(session.wakeMood)/10")
            }

            Section("关联") {
                LabeledContent("入睡前状态", value: listText(session.preSleepState))
                LabeledContent("醒来后状态", value: listText(session.afterWakeState))
                LabeledContent("与用药相关", value: session.relatedMedication ? "是" : "否")
                LabeledContent("与焦虑相关", value: session.relatedAnxiety ? "是" : "否")
                LabeledContent("与身体不适相关", value: session.relatedIllness ? "是" : "否")
            }

            if !session.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(session.note)
                }
            }
        }
        .navigationTitle("睡眠详情")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                SleepSessionFormView(existingSession: session)
            }
        }
    }

    private func durationText(_ session: SleepSession) -> String {
        guard let minutes = session.effectiveDurationMinutes else { return "未记录" }
        return "\(minutes / 60)小时\(minutes % 60)分"
    }

    private func listText(_ values: [String]) -> String {
        values.isEmpty ? "未记录" : values.joined(separator: "、")
    }
}

struct SleepSessionFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    private let existingSession: SleepSession?

    @State private var startTime: Date
    @State private var endTime: Date
    @State private var hasEndTime: Bool
    @State private var sleepType: String
    @State private var sleepQuality: Int
    @State private var wakeEnergy: Int
    @State private var wakeMood: Int
    @State private var preSleepState: Set<String>
    @State private var afterWakeState: Set<String>
    @State private var relatedMedication: Bool
    @State private var relatedAnxiety: Bool
    @State private var relatedIllness: Bool
    @State private var note: String
    @State private var validationMessages: [ValidationMessage] = []

    init(existingSession: SleepSession? = nil, presetType: String? = nil) {
        self.existingSession = existingSession
        let now = Date()
        _startTime = State(initialValue: existingSession?.startTime ?? now)
        _endTime = State(initialValue: existingSession?.endTime ?? now)
        _hasEndTime = State(initialValue: existingSession?.endTime != nil)
        _sleepType = State(initialValue: existingSession?.sleepType ?? presetType ?? "夜间睡眠")
        _sleepQuality = State(initialValue: existingSession?.sleepQuality ?? 5)
        _wakeEnergy = State(initialValue: existingSession?.wakeEnergy ?? 5)
        _wakeMood = State(initialValue: existingSession?.wakeMood ?? 5)
        _preSleepState = State(initialValue: Set(existingSession?.preSleepState ?? []))
        _afterWakeState = State(initialValue: Set(existingSession?.afterWakeState ?? []))
        _relatedMedication = State(initialValue: existingSession?.relatedMedication ?? false)
        _relatedAnxiety = State(initialValue: existingSession?.relatedAnxiety ?? false)
        _relatedIllness = State(initialValue: existingSession?.relatedIllness ?? false)
        _note = State(initialValue: existingSession?.note ?? "")
    }

    var body: some View {
        Form {
            Section {
                Text("睡眠记录只供观察和复诊沟通参考，不是医学判断。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if !displayedValidationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: displayedValidationMessages)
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
                DatePicker("开始时间", selection: $startTime)
                Toggle("记录结束时间", isOn: $hasEndTime)
                if hasEndTime {
                    DatePicker("结束时间", selection: $endTime)
                }
                Picker("睡眠类型", selection: $sleepType) {
                    ForEach(SleepSessionOptions.sleepTypes, id: \.self) { type in
                        Text(type).tag(type)
                    }
                }
            }

            Section("评分") {
                ScorePickerView("睡眠质量", score: $sleepQuality, caption: "0 很差，10 很好")
                ScorePickerView("醒后精力", score: $wakeEnergy, caption: "0 很低，10 很足")
                ScorePickerView("醒后情绪", score: $wakeMood, caption: "0 很低，10 很好")
            }

            Section("状态") {
                MultiSelectChipGroup(title: "入睡前状态", options: SleepSessionOptions.preSleepStates, selected: $preSleepState)
                MultiSelectChipGroup(title: "醒来后状态", options: SleepSessionOptions.afterWakeStates, selected: $afterWakeState)
            }

            Section("关联") {
                Toggle("是否与用药相关", isOn: $relatedMedication)
                Toggle("是否与焦虑相关", isOn: $relatedAnxiety)
                Toggle("是否与身体不适相关", isOn: $relatedIllness)
            }

            Section("备注") {
                TextEditor(text: $note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if note.isEmpty {
                            Text("可选：睡前状态、醒后感受、环境等")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(existingSession == nil ? "新增睡眠记录" : "编辑睡眠记录")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("取消") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") { save() }
            }
        }
    }

    private func quickTypeButton(title: String, type: String, relatedMedication: Bool = false) -> some View {
        Button(title) {
            sleepType = type
            if relatedMedication {
                self.relatedMedication = true
            }
        }
        .buttonStyle(.bordered)
        .font(.footnote)
    }

    private func save() {
        let resolvedEndTime = hasEndTime ? endTime : nil
        let duration = resolvedEndTime.map { max(0, Int($0.timeIntervalSince(startTime) / 60)) }
        validationMessages = SleepSessionValidator.validate(
            startTime: startTime,
            endTime: resolvedEndTime,
            durationMinutes: duration,
            sleepQuality: sleepQuality,
            wakeEnergy: wakeEnergy,
            wakeMood: wakeMood,
            note: note
        )
        guard !validationMessages.hasErrors else { return }

        let now = Date()
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingSession {
            existingSession.startTime = startTime
            existingSession.endTime = resolvedEndTime
            // 表单不单独输入时长：有结束时间则由 effectiveDurationMinutes 计算，否则视为未记录时长。
            existingSession.durationMinutes = nil
            existingSession.sleepType = sleepType
            existingSession.sleepQuality = sleepQuality
            existingSession.wakeEnergy = wakeEnergy
            existingSession.wakeMood = wakeMood
            existingSession.preSleepState = preSleepState.sorted()
            existingSession.afterWakeState = afterWakeState.sorted()
            existingSession.relatedMedication = relatedMedication
            existingSession.relatedAnxiety = relatedAnxiety
            existingSession.relatedIllness = relatedIllness
            existingSession.note = trimmedNote
            existingSession.updatedAt = now
        } else {
            modelContext.insert(SleepSession(
                startTime: startTime,
                endTime: resolvedEndTime,
                sleepType: sleepType,
                sleepQuality: sleepQuality,
                wakeEnergy: wakeEnergy,
                wakeMood: wakeMood,
                preSleepState: preSleepState.sorted(),
                afterWakeState: afterWakeState.sorted(),
                relatedMedication: relatedMedication,
                relatedAnxiety: relatedAnxiety,
                relatedIllness: relatedIllness,
                note: trimmedNote,
                createdAt: now,
                updatedAt: now
            ))
        }

        try? modelContext.save()
        dismiss()
    }

    private var displayedValidationMessages: [ValidationMessage] {
        let duration = hasEndTime ? max(0, Int(endTime.timeIntervalSince(startTime) / 60)) : nil
        let liveWarnings = SleepSessionValidator.validate(
            startTime: startTime,
            endTime: hasEndTime ? endTime : nil,
            durationMinutes: duration,
            sleepQuality: sleepQuality,
            wakeEnergy: wakeEnergy,
            wakeMood: wakeMood,
            note: note
        ).filter { $0.severity == .warning }
        return validationMessages + liveWarnings.filter { warning in
            !validationMessages.contains(where: { $0.text == warning.text })
        }
    }
}

#Preview {
    NavigationStack {
        SleepSessionListView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
