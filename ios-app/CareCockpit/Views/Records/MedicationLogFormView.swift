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
    // A8 模板：本类型的模板列表，按 sortOrder 排，供一键带出；新建「存为模板」用。
    @Query(sort: \RecordTemplate.sortOrder) private var allTemplates: [RecordTemplate]
    @State private var showingSaveTemplateDialog = false
    @State private var newTemplateName = ""

    private var pharmacyItems: [MedicationItem] {
        medicationItems.filter { !$0.isArchived && !$0.name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    private var tagSuggestions: [String] {
        TagFilterService.collectAll(checkIns: allCheckIns, episodes: allEpisodes, medications: allMedications)
    }

    // 只取用药类模板。
    private var medicationTemplates: [RecordTemplate] {
        allTemplates.filter { $0.kind == .medication }
    }

    private let reasonOptions = ["焦虑发作", "睡前", "医生安排", "其他"]
    private let sideEffectOptions = ["困倦", "头晕", "乏力", "注意力下降", "站不稳", "记忆模糊", "其他"]

    init(existingLog: MedicationLog? = nil, recentLogs: [MedicationLog] = []) {
        _viewModel = State(initialValue: MedicationLogFormViewModel(existingLog: existingLog, recentLogs: recentLogs))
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

            // A8 模板：有模板时显示一键带出；底部「存为模板」把当前填写存成下次可复用的模板。
            if !medicationTemplates.isEmpty {
                Section("从模板带出") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(medicationTemplates, id: \.id) { template in
                                Button {
                                    RecordTemplateService.apply(template, to: viewModel)
                                } label: {
                                    Text(template.name)
                                        .font(.footnote)
                                }
                                .buttonStyle(.bordered)
                            }
                        }
                    }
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

            // A8 存为模板：把当前填写存成可复用模板，方便下次一键带出。
            Section {
                Button {
                    newTemplateName = viewModel.medicineName.isEmpty ? "用药模板" : viewModel.medicineName
                    showingSaveTemplateDialog = true
                } label: {
                    Label("把当前内容存为模板", systemImage: "square.and.arrow.down")
                }
            }
        }
        .navigationTitle(viewModel.isNew ? "新增用药记录" : "编辑用药记录")
        .alert("存为模板", isPresented: $showingSaveTemplateDialog) {
            TextField("模板名称", text: $newTemplateName)
            Button("保存") { saveAsTemplate() }
            Button("取消", role: .cancel) {}
        } message: {
            Text("下次新建用药记录时可一键带出这套内容。")
        }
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

    // 用当前表单内容构造负载并落库为模板。失败静默忽略（模板是增强项，不阻断主流程）。
    private func saveAsTemplate() {
        let payload = RecordTemplatePayload(
            medicineName: viewModel.medicineName,
            doseText: viewModel.doseText,
            reason: viewModel.reason,
            sideEffects: viewModel.selectedSideEffects.sorted(),
            note: viewModel.note.isEmpty ? nil : viewModel.note,
            tags: viewModel.selectedTags.isEmpty ? nil : viewModel.selectedTags.sorted()
        )
        try? RecordTemplateService.createTemplate(
            name: newTemplateName,
            kind: .medication,
            payload: payload,
            sortOrder: medicationTemplates.count,
            into: modelContext
        )
    }
}

#Preview {
    NavigationStack {
        MedicationLogFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
