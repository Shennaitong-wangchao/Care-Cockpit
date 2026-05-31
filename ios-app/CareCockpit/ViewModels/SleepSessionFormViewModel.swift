import SwiftData
import SwiftUI

@Observable
final class SleepSessionFormViewModel {
    var startTime: Date
    var endTime: Date
    var hasEndTime: Bool
    var sleepType: String
    var sleepQuality: Int
    var wakeEnergy: Int
    var wakeMood: Int
    var preSleepState: Set<String>
    var afterWakeState: Set<String>
    var relatedMedication: Bool
    var relatedAnxiety: Bool
    var relatedIllness: Bool
    var note: String
    var validationMessages: [ValidationMessage] = []
    var saveError: Error?

    private let existingSession: SleepSession?

    init(existingSession: SleepSession? = nil, presetType: String? = nil, now: Date = Date()) {
        self.existingSession = existingSession
        self.startTime = existingSession?.startTime ?? now
        self.endTime = existingSession?.endTime ?? now
        self.hasEndTime = existingSession?.endTime != nil
        // 睡眠类型默认值优先级：编辑用既有 > 显式 presetType > 按当前时段智能推断（A6，白天默认午睡）。
        let smartType = SmartDefaultsService.sleepTypeDefault(now: now)
        self.sleepType = existingSession?.sleepType ?? presetType ?? smartType
        self.sleepQuality = existingSession?.sleepQuality ?? 5
        self.wakeEnergy = existingSession?.wakeEnergy ?? 5
        self.wakeMood = existingSession?.wakeMood ?? 5
        self.preSleepState = Set(existingSession?.preSleepState ?? [])
        self.afterWakeState = Set(existingSession?.afterWakeState ?? [])
        self.relatedMedication = existingSession?.relatedMedication ?? false
        self.relatedAnxiety = existingSession?.relatedAnxiety ?? false
        self.relatedIllness = existingSession?.relatedIllness ?? false
        self.note = existingSession?.note ?? ""
    }

    var isNew: Bool {
        existingSession == nil
    }

    var displayedValidationMessages: [ValidationMessage] {
        let duration = hasEndTime ? max(0, Int(endTime.timeIntervalSince(startTime) / 60)) : nil
        let liveWarnings = SleepSessionValidator.validate(
            startTime: startTime,
            endTime: hasEndTime ? endTime : nil,
            durationMinutes: duration,
            sleepQuality: sleepQuality,
            wakeEnergy: wakeEnergy,
            wakeMood: wakeMood,
            note: note
        ).filter { $0.severity == .warning }
        return validationMessages + liveWarnings.filter { warning in
            !validationMessages.contains(where: { $0.text == warning.text })
        }
    }

    @discardableResult
    func save(into context: ModelContext) -> Bool {
        let resolvedEndTime = hasEndTime ? endTime : nil
        let duration = resolvedEndTime.map { max(0, Int($0.timeIntervalSince(startTime) / 60)) }
        validationMessages = SleepSessionValidator.validate(
            startTime: startTime,
            endTime: resolvedEndTime,
            durationMinutes: duration,
            sleepQuality: sleepQuality,
            wakeEnergy: wakeEnergy,
            wakeMood: wakeMood,
            note: note
        )
        guard !validationMessages.hasErrors else { return false }

        let now = Date()
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingSession {
            existingSession.startTime = startTime
            existingSession.endTime = resolvedEndTime
            existingSession.durationMinutes = nil
            existingSession.sleepType = sleepType
            existingSession.sleepQuality = sleepQuality
            existingSession.wakeEnergy = wakeEnergy
            existingSession.wakeMood = wakeMood
            existingSession.preSleepState = preSleepState.sorted()
            existingSession.afterWakeState = afterWakeState.sorted()
            existingSession.relatedMedication = relatedMedication
            existingSession.relatedAnxiety = relatedAnxiety
            existingSession.relatedIllness = relatedIllness
            existingSession.note = trimmedNote
            existingSession.updatedAt = now
        } else {
            context.insert(SleepSession(
                startTime: startTime,
                endTime: resolvedEndTime,
                sleepType: sleepType,
                sleepQuality: sleepQuality,
                wakeEnergy: wakeEnergy,
                wakeMood: wakeMood,
                preSleepState: preSleepState.sorted(),
                afterWakeState: afterWakeState.sorted(),
                relatedMedication: relatedMedication,
                relatedAnxiety: relatedAnxiety,
                relatedIllness: relatedIllness,
                note: trimmedNote,
                createdAt: now,
                updatedAt: now
            ))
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
