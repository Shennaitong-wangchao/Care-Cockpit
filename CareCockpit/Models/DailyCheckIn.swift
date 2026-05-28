import Foundation
import SwiftData

@Model
final class DailyCheckIn {
    @Attribute(.unique) var id: UUID
    var date: Date
    var moodScore: Int
    var anxietyScore: Int
    var energyScore: Int
    var sleepHours: Double
    var sleepQuality: Int
    var bodyStatus: String?
    var startupDifficulty: Int
    var note: String
    var createdAt: Date
    var updatedAt: Date

    init(
        id: UUID = UUID(),
        date: Date = Date(),
        moodScore: Int = 5,
        anxietyScore: Int = 5,
        energyScore: Int = 5,
        sleepHours: Double = 7,
        sleepQuality: Int = 5,
        bodyStatus: String? = nil,
        startupDifficulty: Int = 5,
        note: String = "",
        createdAt: Date = Date(),
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.date = date
        self.moodScore = moodScore
        self.anxietyScore = anxietyScore
        self.energyScore = energyScore
        self.sleepHours = sleepHours
        self.sleepQuality = sleepQuality
        self.bodyStatus = bodyStatus
        self.startupDifficulty = startupDifficulty
        self.note = note
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}

