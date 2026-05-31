import SwiftData
import SwiftUI

struct DailyCheckInFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext
    // 历史标签建议，供快速点选复用（B6）。
    @Query private var allCheckIns: [DailyCheckIn]
    @Query private var allEpisodes: [AnxietyEpisode]
    @Query private var allMedications: [MedicationLog]

    @State private var viewModel: DailyCheckInFormViewModel

    private let bodyStatusOptions = ["未填写", "正常", "感冒", "头痛", "胃不舒服", "药后困倦", "其他"]

    private var tagSuggestions: [String] {
        TagFilterService.collectAll(checkIns: allCheckIns, episodes: allEpisodes, medications: allMedications)
    }

    init(existingCheckIn: DailyCheckIn? = nil, recentCheckIns: [DailyCheckIn] = []) {
        _viewModel = State(initialValue: DailyCheckInFormViewModel(existingCheckIn: existingCheckIn, recentCheckIns: recentCheckIns))
    }

    var body: some View {
        Form {
            Section {
                Text("10 秒内完成也可以，细节以后再补。")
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

            Section("日期") {
                DatePicker("记录日期", selection: $viewModel.date, displayedComponents: .date)
            }

            Section("分数") {
                ScorePickerView("心情分", score: $viewModel.moodScore, caption: "0 很低，10 很好")
                ScorePickerView("焦虑分", score: $viewModel.anxietyScore, caption: "0 很低，10 很高")
                ScorePickerView("精力分", score: $viewModel.energyScore, caption: "0 很低，10 很足")
                ScorePickerView("启动困难", score: $viewModel.startupDifficulty, caption: "0 很容易开始，10 很难开始")
            }

            Section("昨夜大致睡眠") {
                Stepper(value: $viewModel.sleepHours, in: 0...24, step: 0.5) {
                    Text("昨夜大致睡眠 \(viewModel.sleepHours, specifier: "%.1f") 小时")
                }
                ScorePickerView("睡眠质量", score: $viewModel.sleepQuality, caption: "0 很差，10 很好")
                Text("更详细的夜间睡眠、午睡和白天补觉，请在睡眠记录中填写。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("身体状态") {
                Picker("身体状态", selection: $viewModel.bodyStatus) {
                    ForEach(bodyStatusOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
            }

            Section("标签") {
                TagInputView(selected: $viewModel.selectedTags, suggestions: tagSuggestions)
            }

            Section("备注") {
                TextEditor(text: $viewModel.note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if viewModel.note.isEmpty {
                            Text("可选：今天影响状态的事")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(viewModel.isNew ? "新增今日状态" : "编辑今日状态")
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
        DailyCheckInFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
