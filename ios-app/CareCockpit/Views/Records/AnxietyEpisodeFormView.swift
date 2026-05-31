import SwiftData
import SwiftUI

struct AnxietyEpisodeFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext
    // 历史标签建议：汇总三类带 tags 的记录已用过的标签，供本表单快速点选复用（B6）。
    @Query private var allEpisodes: [AnxietyEpisode]
    @Query private var allCheckIns: [DailyCheckIn]
    @Query private var allMedications: [MedicationLog]

    @State private var viewModel: AnxietyEpisodeFormViewModel
    // A8 模板：本类型模板列表，供一键带出与「存为模板」。
    @Query(sort: \RecordTemplate.sortOrder) private var allTemplates: [RecordTemplate]
    @State private var showingSaveTemplateDialog = false
    @State private var newTemplateName = ""

    private var tagSuggestions: [String] {
        TagFilterService.collectAll(checkIns: allCheckIns, episodes: allEpisodes, medications: allMedications)
    }

    private var anxietyTemplates: [RecordTemplate] {
        allTemplates.filter { $0.kind == .anxietyEpisode }
    }

    private let symptomOptions = ["心慌", "胸闷", "手抖", "头晕", "想哭", "害怕", "失控感", "呼吸急促", "胃不舒服", "其他"]
    private let triggerOptions = ["学习", "家庭", "身体不适", "睡眠不足", "人际关系", "任务太大", "药物相关", "不明原因", "其他"]
    private let copingOptions = ["睡觉", "呼吸练习", "喝水", "找家人", "找医生/咨询师", "服药", "出门短距离走走", "暂停学习", "其他"]

    init(existingEpisode: AnxietyEpisode? = nil) {
        _viewModel = State(initialValue: AnxietyEpisodeFormViewModel(existingEpisode: existingEpisode))
    }

    var body: some View {
        Form {
            Section {
                Text("只记录发生了什么，不需要把原因说清楚。")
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

            // A8 模板带出：有模板时一键填入典型发作组合。
            if !anxietyTemplates.isEmpty {
                Section("从模板带出") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(anxietyTemplates, id: \.id) { template in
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

            Section("时间") {
                DatePicker("开始时间", selection: $viewModel.startTime)
                Toggle("记录结束时间", isOn: $viewModel.hasEndTime)
                if viewModel.hasEndTime {
                    DatePicker("结束时间", selection: $viewModel.endTime)
                }
            }

            Section("强度") {
                ScorePickerView("焦虑强度", score: $viewModel.intensity, caption: "0 很低，10 很强")
            }

            Section("症状") {
                MultiSelectChipGroup(options: symptomOptions, selected: $viewModel.selectedSymptoms)
            }

            Section("触发因素") {
                MultiSelectChipGroup(options: triggerOptions, selected: $viewModel.selectedTriggers)
            }

            Section("缓解方式") {
                MultiSelectChipGroup(options: copingOptions, selected: $viewModel.selectedCopingActions)
                Toggle("这次有按医嘱服药记录", isOn: $viewModel.medicationTaken)
            }

            Section("标签") {
                TagInputView(selected: $viewModel.selectedTags, suggestions: tagSuggestions)
            }

            Section("备注") {
                TextEditor(text: $viewModel.note)
                    .frame(minHeight: 100)
                    .overlay(alignment: .topLeading) {
                        if viewModel.note.isEmpty {
                            Text("可选：补充环境、持续时间或身体感受")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }

            // A8 存为模板：把当前症状/触发/缓解组合存成可复用模板。
            Section {
                Button {
                    newTemplateName = "焦虑发作模板"
                    showingSaveTemplateDialog = true
                } label: {
                    Label("把当前内容存为模板", systemImage: "square.and.arrow.down")
                }
            }
        }
        .navigationTitle(viewModel.isNew ? "新增焦虑发作" : "编辑焦虑发作")
        .alert("存为模板", isPresented: $showingSaveTemplateDialog) {
            TextField("模板名称", text: $newTemplateName)
            Button("保存") { saveAsTemplate() }
            Button("取消", role: .cancel) {}
        } message: {
            Text("下次新建发作记录时可一键带出这套内容。")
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
            intensity: viewModel.intensity,
            symptoms: viewModel.selectedSymptoms.sorted(),
            triggers: viewModel.selectedTriggers.sorted(),
            copingActions: viewModel.selectedCopingActions.sorted(),
            note: viewModel.note.isEmpty ? nil : viewModel.note,
            tags: viewModel.selectedTags.isEmpty ? nil : viewModel.selectedTags.sorted()
        )
        try? RecordTemplateService.createTemplate(
            name: newTemplateName,
            kind: .anxietyEpisode,
            payload: payload,
            sortOrder: anxietyTemplates.count,
            into: modelContext
        )
    }
}

#Preview {
    NavigationStack {
        AnxietyEpisodeFormView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
