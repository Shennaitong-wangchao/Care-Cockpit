import Foundation
import SwiftData

// MARK: - RecordTemplateService（A8 模板存取与一键带出 / 契约 WS-4.5）
// 负责：① 从一条已有记录抽出模板负载（存模板）；② 把模板负载「带出」到表单 ViewModel（一键复用）。
// 抽取与带出都是纯逻辑，便于单测「模板带出」。落库部分薄封装 insert+save。

enum RecordTemplateService {

    // MARK: - 从已有记录抽取负载（存模板用）

    static func payload(from log: MedicationLog) -> RecordTemplatePayload {
        RecordTemplatePayload(
            medicineName: log.medicineName,
            doseText: log.doseText,
            reason: log.reason,
            sideEffects: log.sideEffects,
            note: log.note.isEmpty ? nil : log.note,
            tags: log.tags.isEmpty ? nil : log.tags
        )
    }

    static func payload(from episode: AnxietyEpisode) -> RecordTemplatePayload {
        RecordTemplatePayload(
            intensity: episode.intensity,
            symptoms: episode.symptoms,
            triggers: episode.triggers,
            copingActions: episode.copingActions,
            note: episode.note.isEmpty ? nil : episode.note,
            tags: episode.tags.isEmpty ? nil : episode.tags
        )
    }

    // MARK: - 创建模板（薄封装：构造 + insert + save）

    @discardableResult
    static func createTemplate(
        name: String,
        kind: RecordTemplateKind,
        payload: RecordTemplatePayload,
        sortOrder: Int = 0,
        into context: ModelContext,
        now: Date = Date()
    ) throws -> RecordTemplate {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let template = RecordTemplate(
            name: trimmed.isEmpty ? kind.displayName : trimmed,
            kind: kind,
            payload: payload,
            sortOrder: sortOrder,
            createdAt: now,
            updatedAt: now
        )
        context.insert(template)
        try context.saveWithFeedback()
        return template
    }

    // MARK: - 一键带出：把模板负载应用到表单 ViewModel
    // 只覆盖模板里有值（非 nil）的字段，未提供的字段保持表单原值，避免清空用户已填内容。

    static func apply(_ template: RecordTemplate, to vm: MedicationLogFormViewModel) {
        let p = template.payload
        if let name = p.medicineName { vm.medicineName = name }
        if let dose = p.doseText { vm.doseText = dose }
        if let reason = p.reason { vm.reason = reason }
        if let sideEffects = p.sideEffects { vm.selectedSideEffects = Set(sideEffects) }
        if let note = p.note { vm.note = note }
        if let tags = p.tags { vm.selectedTags = Set(tags) }
    }

    static func apply(_ template: RecordTemplate, to vm: AnxietyEpisodeFormViewModel) {
        let p = template.payload
        if let intensity = p.intensity { vm.intensity = intensity }
        if let symptoms = p.symptoms { vm.selectedSymptoms = Set(symptoms) }
        if let triggers = p.triggers { vm.selectedTriggers = Set(triggers) }
        if let coping = p.copingActions { vm.selectedCopingActions = Set(coping) }
        if let note = p.note { vm.note = note }
        if let tags = p.tags { vm.selectedTags = Set(tags) }
    }
}
