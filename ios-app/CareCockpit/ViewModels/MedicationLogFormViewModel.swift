import SwiftData
import SwiftUI

@Observable
final class MedicationLogFormViewModel {
    var time: Date
    var medicineName: String
    var doseText: String
    var reason: String
    var effectOnsetMinutesText: String
    var sedationLevel: Int
    var sedationDurationHoursText: String
    var selectedSideEffects: Set<String>
    var note: String
    var selectedTags: Set<String>
    var validationMessages: [ValidationMessage] = []
    var saveError: Error?

    private let existingLog: MedicationLog?

    init(existingLog: MedicationLog? = nil, recentLogs: [MedicationLog] = [], now: Date = Date()) {
        self.existingLog = existingLog
        // 新建时按时间/上次输入预填智能默认值（A6）；编辑时一律用既有值，不覆盖。
        let defaults: SmartDefaultsService.MedicationDefaults? = existingLog == nil
            ? SmartDefaultsService.medicationDefaults(recentLogs: recentLogs, now: now)
            : nil
        self.time = existingLog?.time ?? now
        self.medicineName = existingLog?.medicineName ?? defaults?.medicineName ?? ""
        self.doseText = existingLog?.doseText ?? defaults?.doseText ?? "按医嘱"
        self.reason = existingLog?.reason ?? defaults?.reason ?? "医生安排"
        self.effectOnsetMinutesText = existingLog?.effectOnsetMinutes.map(String.init) ?? ""
        self.sedationLevel = existingLog?.sedationLevel ?? 0
        self.sedationDurationHoursText = existingLog?.sedationDurationHours.map { String(format: "%.1f", $0) } ?? ""
        self.selectedSideEffects = Set(existingLog?.sideEffects ?? [])
        self.note = existingLog?.note ?? ""
        self.selectedTags = Set(existingLog?.tags ?? [])
    }

    var isNew: Bool {
        existingLog == nil
    }

    func selectPharmacyItem(_ item: MedicationItem) {
        medicineName = item.name
        if !item.currentDose.isEmpty {
            doseText = item.currentDose
        }
    }

    @discardableResult
    func save(into context: ModelContext) -> Bool {
        validationMessages = MedicationLogValidator.validate(
            medicineName: medicineName,
            doseText: doseText,
            sedationLevel: sedationLevel,
            sedationDurationHoursText: sedationDurationHoursText
        )
        guard !validationMessages.hasErrors else { return false }

        let now = Date()
        let trimmedMedicineName = medicineName.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedDose = doseText.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedName = trimmedMedicineName.isEmpty ? "未填写" : trimmedMedicineName
        let normalizedDose = trimmedDose.isEmpty ? "按医嘱" : trimmedDose
        let effectOnset = Int(effectOnsetMinutesText.trimmingCharacters(in: .whitespacesAndNewlines))
        let sedationDuration = Double(sedationDurationHoursText.trimmingCharacters(in: .whitespacesAndNewlines))
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)
        // 标签归一化：trim + 去空 + 去重 + 排序，与 TagFilterService 口径一致。
        let normalizedTags = Set(selectedTags.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) })
            .filter { !$0.isEmpty }
            .sorted()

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
            existingLog.tags = normalizedTags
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
                tags: normalizedTags,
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
