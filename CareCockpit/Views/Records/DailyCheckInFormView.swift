import SwiftData
import SwiftUI

struct DailyCheckInFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    private let existingCheckIn: DailyCheckIn?

    @State private var date: Date
    @State private var moodScore: Int
    @State private var anxietyScore: Int
    @State private var energyScore: Int
    @State private var sleepHours: Double
    @State private var sleepQuality: Int
    @State private var bodyStatus: String
    @State private var startupDifficulty: Int
    @State private var note: String
    @State private var validationMessages: [ValidationMessage] = []

    private let bodyStatusOptions = ["未填写", "正常", "感冒", "头痛", "胃不舒服", "药后困倦", "其他"]

    init(existingCheckIn: DailyCheckIn? = nil) {
        self.existingCheckIn = existingCheckIn
        _date = State(initialValue: existingCheckIn?.date ?? Date())
        _moodScore = State(initialValue: existingCheckIn?.moodScore ?? 5)
        _anxietyScore = State(initialValue: existingCheckIn?.anxietyScore ?? 5)
        _energyScore = State(initialValue: existingCheckIn?.energyScore ?? 5)
        _sleepHours = State(initialValue: existingCheckIn?.sleepHours ?? 7)
        _sleepQuality = State(initialValue: existingCheckIn?.sleepQuality ?? 5)
        _bodyStatus = State(initialValue: existingCheckIn?.bodyStatus ?? "未填写")
        _startupDifficulty = State(initialValue: existingCheckIn?.startupDifficulty ?? 5)
        _note = State(initialValue: existingCheckIn?.note ?? "")
    }

    var body: some View {
        Form {
            Section {
                Text("10 秒内完成也可以，细节以后再补。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if !displayedValidationMessages.isEmpty {
                Section {
                    ValidationMessageList(messages: displayedValidationMessages)
                }
            }

            Section("日期") {
                DatePicker("记录日期", selection: $date, displayedComponents: .date)
            }

            Section("分数") {
                ScorePickerView("心情分", score: $moodScore, caption: "0 很低，10 很好")
                ScorePickerView("焦虑分", score: $anxietyScore, caption: "0 很低，10 很高")
                ScorePickerView("精力分", score: $energyScore, caption: "0 很低，10 很足")
                ScorePickerView("启动困难", score: $startupDifficulty, caption: "0 很容易开始，10 很难开始")
            }

            Section("昨夜大致睡眠") {
                Stepper(value: $sleepHours, in: 0...24, step: 0.5) {
                    Text("昨夜大致睡眠 \(sleepHours, specifier: "%.1f") 小时")
                }
                ScorePickerView("睡眠质量", score: $sleepQuality, caption: "0 很差，10 很好")
                Text("更详细的夜间睡眠、午睡和白天补觉，请在睡眠记录中填写。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("身体状态") {
                Picker("身体状态", selection: $bodyStatus) {
                    ForEach(bodyStatusOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
            }

            Section("备注") {
                TextEditor(text: $note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if note.isEmpty {
                            Text("可选：今天影响状态的事")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(existingCheckIn == nil ? "新增今日状态" : "编辑今日状态")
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
        validationMessages = DailyCheckInValidator.validate(
            moodScore: moodScore,
            anxietyScore: anxietyScore,
            energyScore: energyScore,
            sleepHours: sleepHours,
            sleepQuality: sleepQuality,
            startupDifficulty: startupDifficulty,
            note: note
        )
        guard !validationMessages.hasErrors else { return }

        let now = Date()
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedBodyStatus = bodyStatus == "未填写" ? nil : bodyStatus

        if let existingCheckIn {
            existingCheckIn.date = date
            existingCheckIn.moodScore = moodScore
            existingCheckIn.anxietyScore = anxietyScore
            existingCheckIn.energyScore = energyScore
            existingCheckIn.sleepHours = sleepHours
            existingCheckIn.sleepQuality = sleepQuality
            existingCheckIn.bodyStatus = normalizedBodyStatus
            existingCheckIn.startupDifficulty = startupDifficulty
            existingCheckIn.note = trimmedNote
            existingCheckIn.updatedAt = now
        } else {
            let checkIn = DailyCheckIn(
                date: date,
                moodScore: moodScore,
                anxietyScore: anxietyScore,
                energyScore: energyScore,
                sleepHours: sleepHours,
                sleepQuality: sleepQuality,
                bodyStatus: normalizedBodyStatus,
                startupDifficulty: startupDifficulty,
                note: trimmedNote,
                createdAt: now,
                updatedAt: now
            )
            modelContext.insert(checkIn)
        }

        try? modelContext.save()
        dismiss()
    }

    private var displayedValidationMessages: [ValidationMessage] {
        let liveMessages = DailyCheckInValidator.validate(
            moodScore: moodScore,
            anxietyScore: anxietyScore,
            energyScore: energyScore,
            sleepHours: sleepHours,
            sleepQuality: sleepQuality,
            startupDifficulty: startupDifficulty,
            note: note
        ).filter { $0.severity == .warning }
        return validationMessages + liveMessages.filter { warning in
            !validationMessages.contains(where: { $0.text == warning.text })
        }
    }
}

#Preview {
    NavigationStack {
        DailyCheckInFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
