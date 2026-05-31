import SwiftData
import SwiftUI

@Observable
final class StudyFrictionFormViewModel {
    var time: Date
    var subject: String
    var plannedTask: String
    var selectedFrictionTypes: Set<String>
    var minimumNextStep: String
    var completedMinimumStep: Bool
    var note: String
    var validationMessages: [ValidationMessage] = []
    var saveError: Error?

    private let existingLog: StudyFrictionLog?

    init(existingLog: StudyFrictionLog? = nil, recentLogs: [StudyFrictionLog] = []) {
        self.existingLog = existingLog
        // 新建时最小下一步取最近常用动作（A6）；编辑时用既有值。
        let stepDefault = existingLog == nil
            ? SmartDefaultsService.minimumNextStepDefault(recentLogs: recentLogs)
            : "只打开书"
        self.time = existingLog?.time ?? Date()
        self.subject = existingLog?.subject ?? "未填写"
        self.plannedTask = existingLog?.plannedTask ?? ""
        self.selectedFrictionTypes = Set(existingLog?.frictionTypes ?? [])
        self.minimumNextStep = existingLog?.minimumNextStep ?? stepDefault
        self.completedMinimumStep = existingLog?.completedMinimumStep ?? false
        self.note = existingLog?.note ?? ""
    }

    var isNew: Bool {
        existingLog == nil
    }

    @discardableResult
    func save(into context: ModelContext) -> Bool {
        validationMessages = StudyFrictionValidator.validate(
            plannedTask: plannedTask,
            minimumNextStep: minimumNextStep
        )
        guard !validationMessages.hasErrors else { return false }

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
            context.insert(log)
        }

        do {
            try context.saveWithFeedback()
            saveError = nil
            return true
        } catch {
            saveError = error
            return false
        }
    }
}
