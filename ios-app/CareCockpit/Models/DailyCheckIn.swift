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
    // 声明级默认值供 SwiftData 轻量迁移给旧 store 补列，缺失即取 []。
    private var tagsJSON: String = "[]"
    var createdAt: Date
    var updatedAt: Date

    // 用户自定义标签（服务 B6 自由探索），私有 JSON 列 + StringArrayCoding，缺失即取 []。
    var tags: [String] {
        get { StringArrayCoding.decode(tagsJSON) }
        set { tagsJSON = StringArrayCoding.encode(newValue) }
    }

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
        tags: [String] = [],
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
        self.tagsJSON = StringArrayCoding.encode(tags)
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}

