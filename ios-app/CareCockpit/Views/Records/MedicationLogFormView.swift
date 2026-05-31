import SwiftData
import SwiftUI

struct MedicationLogFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \MedicationItem.sortOrder) private var medicationItems: [MedicationItem]
    // 历史标签建议，供快速点选复用（B6）。
    @Query private var allMedications: [MedicationLog]
    @Query private var allCheckIns: [DailyCheckIn]
    @Query private var allEpisodes: [AnxietyEpisode]

    @State private var viewModel: MedicationLogFormViewModel

    private var pharmacyItems: [MedicationItem] {
        medicationItems.filter { !$0.isArchived && !$0.name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    private var tagSuggestions: [String] {
        TagFilterService.collectAll(checkIns: allCheckIns, episodes: allEpisodes, medications: allMedications)
    }

    private let reasonOptions = ["焦虑发作", "睡前", "医生安排", "其他"]
    private let sideEffectOptions = ["困倦", "头晕", "乏力", "注意力下降", "站不稳", "记忆模糊", "其他"]

    init(existingLog: MedicationLog? = nil) {
        _viewModel = State(initialValue: MedicationLogFormViewModel(existingLog: existingLog))
    }

    var body: some View {
        Form {
            Section {
                SafetyBanner(
                    text: "这里只记录用药情况，不能替你决定加药、减药或停药。用药调整一定要问医生。",
                    style: .medication
                )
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

            Section("用药信息") {
                DatePicker("时间", selection: $viewModel.time)
                if !pharmacyItems.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("从我的药里点选")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(pharmacyItems, id: \.id) { item in
                                    Button {
                                        viewModel.selectPharmacyItem(item)
                                    } label: {
                                        Text(item.name)
                                            .font(.footnote)
                                    }
                                    .buttonStyle(.bordered)
                                    .tint(viewModel.medicineName == item.name ? .accentColor : nil)
                                }
                            }
                        }
                    }
                }
                TextField("药物名称", text: $viewModel.medicineName)
                    .textInputAutocapitalization(.never)
                TextField("剂量，例如 1片 或 按医嘱", text: $viewModel.doseText)
                Picker("原因", selection: $viewModel.reason) {
                    ForEach(reasonOptions, id: \.self) { option in
                        Text(option).tag(option)
                    }
                }
            }

            Section("药后状态") {
                TextField("起效时间（分钟，可选）", text: $viewModel.effectOnsetMinutesText)
                    .keyboardType(.numberPad)
                ScorePickerView("镇静程度", score: $viewModel.sedationLevel, caption: "0 没有，10 很强")
                TextField("镇静持续时间（小时，可选）", text: $viewModel.sedationDurationHoursText)
                    .keyboardType(.decimalPad)
                MultiSelectChipGroup(options: sideEffectOptions, selected: $viewModel.selectedSideEffects)
            }

            Section("标签") {
                TagInputView(selected: $viewModel.selectedTags, suggestions: tagSuggestions)
            }

            Section("备注") {
                TextEditor(text: $viewModel.note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if viewModel.note.isEmpty {
                            Text("可选：药后感受、困倦持续等")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }
        }
        .navigationTitle(viewModel.isNew ? "新增用药记录" : "编辑用药记录")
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
        MedicationLogFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
