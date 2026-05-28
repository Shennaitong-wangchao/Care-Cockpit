import SwiftData
import SwiftUI

struct MedicationLogFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    @State private var time = Date()
    @State private var medicineName = ""
    @State private var doseText = "按医嘱"
    @State private var reason = "医生安排"
    @State private var effectOnsetMinutesText = ""
    @State private var sedationLevel = 0
    @State private var sedationDurationHoursText = ""
    @State private var selectedSideEffects: Set<String> = []
    @State private var note = ""

    private let reasonOptions = ["焦虑发作", "睡前", "医生安排", "其他"]
    private let sideEffectOptions = ["困倦", "头晕", "乏力", "注意力下降", "站不稳", "记忆模糊", "其他"]

    var body: some View {
        Form {
            Section {
                SafetyBanner(
                    text: "本 App 只记录用药情况，不提供加药、减药、停药建议。请严格遵医嘱，用药调整请咨询医生。",
                    style: .medication
                )
            }

            Section("用药信息") {
                DatePicker("时间", selection: $time)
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
        .navigationTitle("记录用药")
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
        let trimmedMedicineName = medicineName.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedDose = doseText.trimmingCharacters(in: .whitespacesAndNewlines)
        let log = MedicationLog(
            time: time,
            medicineName: trimmedMedicineName.isEmpty ? "未填写" : trimmedMedicineName,
            doseText: trimmedDose.isEmpty ? "按医嘱" : trimmedDose,
            reason: reason,
            effectOnsetMinutes: Int(effectOnsetMinutesText.trimmingCharacters(in: .whitespacesAndNewlines)),
            sedationLevel: sedationLevel,
            sedationDurationHours: Double(sedationDurationHoursText.trimmingCharacters(in: .whitespacesAndNewlines)),
            sideEffects: selectedSideEffects.sorted(),
            note: note.trimmingCharacters(in: .whitespacesAndNewlines)
        )
        modelContext.insert(log)
        try? modelContext.save()
        dismiss()
    }
}

#Preview {
    NavigationStack {
        MedicationLogFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, AppSettings.self], inMemory: true)
}

