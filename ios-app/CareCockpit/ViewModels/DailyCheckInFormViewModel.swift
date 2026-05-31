import SwiftData
import SwiftUI

@Observable
final class DailyCheckInFormViewModel {
    var date: Date
    var moodScore: Int
    var anxietyScore: Int
    var energyScore: Int
    var sleepHours: Double
    var sleepQuality: Int
    var bodyStatus: String
    var startupDifficulty: Int
    var note: String
    var selectedTags: Set<String>
    var validationMessages: [ValidationMessage] = []
    var saveError: Error?

    private let existingCheckIn: DailyCheckIn?

    init(existingCheckIn: DailyCheckIn? = nil) {
        self.existingCheckIn = existingCheckIn
        self.date = existingCheckIn?.date ?? Date()
        self.moodScore = existingCheckIn?.moodScore ?? 5
        self.anxietyScore = existingCheckIn?.anxietyScore ?? 5
        self.energyScore = existingCheckIn?.energyScore ?? 5
        self.sleepHours = existingCheckIn?.sleepHours ?? 7
        self.sleepQuality = existingCheckIn?.sleepQuality ?? 5
        self.bodyStatus = existingCheckIn?.bodyStatus ?? "未填写"
        self.startupDifficulty = existingCheckIn?.startupDifficulty ?? 5
        self.note = existingCheckIn?.note ?? ""
        self.selectedTags = Set(existingCheckIn?.tags ?? [])
    }

    var isNew: Bool {
        existingCheckIn == nil
    }

    var displayedValidationMessages: [ValidationMessage] {
        let liveWarnings = validate().filter { $0.severity == .warning }
        return validationMessages + liveWarnings.filter { warning in
            !validationMessages.contains(where: { $0.text == warning.text })
        }
    }

    func validate() -> [ValidationMessage] {
        DailyCheckInValidator.validate(
            moodScore: moodScore,
            anxietyScore: anxietyScore,
            energyScore: energyScore,
            sleepHours: sleepHours,
            sleepQuality: sleepQuality,
            startupDifficulty: startupDifficulty,
            note: note
        )
    }

    @discardableResult
    func save(into context: ModelContext) -> Bool {
        let messages = validate()
        validationMessages = messages
        guard !messages.hasErrors else { return false }

        let now = Date()
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedBodyStatus = bodyStatus == "未填写" ? nil : bodyStatus
        // 标签归一化：trim + 去空 + 去重 + 排序，与 TagFilterService 口径一致。
        let normalizedTags = Set(selectedTags.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) })
            .filter { !$0.isEmpty }
            .sorted()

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
            existingCheckIn.tags = normalizedTags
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
                tags: normalizedTags,
                createdAt: now,
                updatedAt: now
            )
            context.insert(checkIn)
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
