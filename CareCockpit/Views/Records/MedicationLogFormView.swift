import SwiftData
import SwiftUI

struct MedicationLogFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \MedicationItem.sortOrder) private var medicationItems: [MedicationItem]

    private let existingLog: MedicationLog?

    private var pharmacyItems: [MedicationItem] {
        medicationItems.filter { !$0.isArchived && !$0.name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    @State private var time: Date
    @State private var medicineName: String
    @State private var doseText: String
    @State private var reason: String
    @State private var effectOnsetMinutesText: String
    @State private var sedationLevel: Int
    @State private var sedationDurationHoursText: String
    @State private var selectedSideEffects: Set<String>
    @State private var note: String
    @State private var validationMessages: [ValidationMessage] = []

    private let reasonOptions = ["焦虑发作", "睡前", "医生安排", "其他"]
    private let sideEffectOptions = ["困倦", "头晕", "乏力", "注意力下降", "站不稳", "记忆模糊", "其他"]

    init(existingLog: MedicationLog? = nil) {
        self.existingLog = existingLog
        _time = State(initialValue: existingLog?.time ?? Date())
        _medicineName = State(initialValue: existingLog?.medicineName ?? "")
        _doseText = State(initialValue: existingLog?.doseText ?? "按医嘱")
        _reason = State(initialValue: existingLog?.reason ?? "医生安排")
        _effectOnsetMinutesText = State(initialValue: existingLog?.effectOnsetMinutes.map(String.init) ?? "")
        _sedationLevel = State(initialValue: existingLog?.sedationLevel ?? 0)
        _sedationDurationHoursText = State(initialValue: existingLog?.sedationDurationHours.map { String(format: "%.1f", $0) } ?? "")
        _selectedSideEffects = State(initialValue: Set(existingLog?.sideEffects ?? []))
        _note = State(initialValue: existingLog?.note ?? "")
    }

    var body: some View {
        Form {
            Section {
                SafetyBanner(
                    text: "这里只记录用药情况，不能替你决定加药、减药或停药。用药调整一定要问医生。",
                    style: .medication
                )
            }

            if !validationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: validationMessages)
                }
            }

            Section("用药信息") {
                DatePicker("时间", selection: $time)
                if !pharmacyItems.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("从我的药里点选")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(pharmacyItems, id: \.id) { item in
                                    Button {
                                        selectPharmacyItem(item)
                                    } label: {
                                        Text(item.name)
                                            .font(.footnote)
                                    }
                                    .buttonStyle(.bordered)
                                    .tint(medicineName == item.name ? .accentColor : nil)
                                }
                            }
                        }
                    }
                }
                TextField("药物名称", text: $medicineName)
                    .textInputAutocapitalization(.never)
                TextField("剂量，例如 0.5mg 或 按医嘱", text: $doseText)
                Picker("原因", selection: $reason) {
                    ForEach(reasonOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
            }

            Section("药后状态") {
                TextField("起效时间（分钟，可选）", text: $effectOnsetMinutesText)
                    .keyboardType(.numberPad)
                ScorePickerView("镇静程度", score: $sedationLevel, caption: "0 没有，10 很强")
                TextField("镇静持续时间（小时，可选）", text: $sedationDurationHoursText)
                    .keyboardType(.decimalPad)
                MultiSelectChipGroup(options: sideEffectOptions, selected: $selectedSideEffects)
            }

            Section("备注") {
                TextEditor(text: $note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if note.isEmpty {
                            Text("可选：药后感受、困倦持续等")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(existingLog == nil ? "新增用药记录" : "编辑用药记录")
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

    private func selectPharmacyItem(_ item: MedicationItem) {
        medicineName = item.name
        // 带出当前用量作为默认剂量，仍可手动改。
        if !item.currentDose.isEmpty {
            doseText = item.currentDose
        }
    }

    private func save() {
        validationMessages = MedicationLogValidator.validate(
            medicineName: medicineName,
            doseText: doseText,
            sedationLevel: sedationLevel,
            sedationDurationHoursText: sedationDurationHoursText
        )
        guard !validationMessages.hasErrors else { return }

        let now = Date()
        let trimmedMedicineName = medicineName.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedDose = doseText.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedName = trimmedMedicineName.isEmpty ? "未填写" : trimmedMedicineName
        let normalizedDose = trimmedDose.isEmpty ? "按医嘱" : trimmedDose
        let effectOnset = Int(effectOnsetMinutesText.trimmingCharacters(in: .whitespacesAndNewlines))
        let sedationDuration = Double(sedationDurationHoursText.trimmingCharacters(in: .whitespacesAndNewlines))
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingLog {
            existingLog.time = time
            existingLog.medicineName = normalizedName
            existingLog.doseText = normalizedDose
            existingLog.reason = reason
            existingLog.effectOnsetMinutes = effectOnset
            existingLog.sedationLevel = sedationLevel
            existingLog.sedationDurationHours = sedationDuration
            existingLog.sideEffects = selectedSideEffects.sorted()
            existingLog.note = trimmedNote
            existingLog.updatedAt = now
        } else {
            let log = MedicationLog(
                time: time,
                medicineName: normalizedName,
                doseText: normalizedDose,
                reason: reason,
                effectOnsetMinutes: effectOnset,
                sedationLevel: sedationLevel,
                sedationDurationHours: sedationDuration,
                sideEffects: selectedSideEffects.sorted(),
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
        MedicationLogFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
