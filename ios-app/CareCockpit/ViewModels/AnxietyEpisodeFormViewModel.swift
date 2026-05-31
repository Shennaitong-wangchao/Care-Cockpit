import SwiftData
import SwiftUI

@Observable
final class AnxietyEpisodeFormViewModel {
    var startTime: Date
    var hasEndTime: Bool
    var endTime: Date
    var intensity: Int
    var selectedSymptoms: Set<String>
    var selectedTriggers: Set<String>
    var selectedCopingActions: Set<String>
    var medicationTaken: Bool
    var note: String
    var validationMessages: [ValidationMessage] = []
    var saveError: Error?

    private let existingEpisode: AnxietyEpisode?

    init(existingEpisode: AnxietyEpisode? = nil) {
        self.existingEpisode = existingEpisode
        self.startTime = existingEpisode?.startTime ?? Date()
        self.hasEndTime = existingEpisode?.endTime != nil
        self.endTime = existingEpisode?.endTime ?? Date()
        self.intensity = existingEpisode?.intensity ?? 5
        self.selectedSymptoms = Set(existingEpisode?.symptoms ?? [])
        self.selectedTriggers = Set(existingEpisode?.triggers ?? [])
        self.selectedCopingActions = Set(existingEpisode?.copingActions ?? [])
        self.medicationTaken = existingEpisode?.medicationTaken ?? false
        self.note = existingEpisode?.note ?? ""
    }

    var isNew: Bool {
        existingEpisode == nil
    }

    var displayedValidationMessages: [ValidationMessage] {
        let liveWarnings = validate().filter { $0.severity == .warning }
        return validationMessages + liveWarnings.filter { warning in
            !validationMessages.contains(where: { $0.text == warning.text })
        }
    }

    func validate() -> [ValidationMessage] {
        AnxietyEpisodeValidator.validate(
            startTime: startTime,
            endTime: hasEndTime ? endTime : nil,
            intensity: intensity,
            symptoms: selectedSymptoms,
            triggers: selectedTriggers,
            copingActions: selectedCopingActions
        )
    }

    @discardableResult
    func save(into context: ModelContext) -> Bool {
        let messages = validate()
        validationMessages = messages
        guard !messages.hasErrors else { return false }

        let now = Date()
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingEpisode {
            existingEpisode.startTime = startTime
            existingEpisode.endTime = hasEndTime ? endTime : nil
            existingEpisode.intensity = intensity
            existingEpisode.symptoms = selectedSymptoms.sorted()
            existingEpisode.triggers = selectedTriggers.sorted()
            existingEpisode.copingActions = selectedCopingActions.sorted()
            existingEpisode.medicationTaken = medicationTaken
            existingEpisode.note = trimmedNote
            existingEpisode.updatedAt = now
        } else {
            let episode = AnxietyEpisode(
                startTime: startTime,
                endTime: hasEndTime ? endTime : nil,
                intensity: intensity,
                symptoms: selectedSymptoms.sorted(),
                triggers: selectedTriggers.sorted(),
                copingActions: selectedCopingActions.sorted(),
                medicationTaken: medicationTaken,
                note: trimmedNote,
                createdAt: now,
                updatedAt: now
            )
            context.insert(episode)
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
