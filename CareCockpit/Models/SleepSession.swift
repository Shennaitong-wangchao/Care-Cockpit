import Foundation
import SwiftData

@Model
final class SleepSession {
    @Attribute(.unique) var id: UUID
    var startTime: Date
    var endTime: Date?
    var durationMinutes: Int?
    var sleepType: String
    var sleepQuality: Int
    var wakeEnergy: Int
    var wakeMood: Int
    private var preSleepStateJSON: String
    private var afterWakeStateJSON: String
    var relatedMedication: Bool
    var relatedAnxiety: Bool
    var relatedIllness: Bool
    var note: String
    var isSampleData: Bool?
    var createdAt: Date
    var updatedAt: Date?

    var preSleepState: [String] {
        get { StringArrayCoding.decode(preSleepStateJSON) }
        set { preSleepStateJSON = StringArrayCoding.encode(newValue) }
    }

    var afterWakeState: [String] {
        get { StringArrayCoding.decode(afterWakeStateJSON) }
        set { afterWakeStateJSON = StringArrayCoding.encode(newValue) }
    }

    var effectiveDurationMinutes: Int? {
        if let endTime {
            return max(0, Int(endTime.timeIntervalSince(startTime) / 60))
        }
        return durationMinutes
    }

    init(
        id: UUID = UUID(),
        startTime: Date = Date(),
        endTime: Date? = nil,
        durationMinutes: Int? = nil,
        sleepType: String = "夜间睡眠",
        sleepQuality: Int = 5,
        wakeEnergy: Int = 5,
        wakeMood: Int = 5,
        preSleepState: [String] = [],
        afterWakeState: [String] = [],
        relatedMedication: Bool = false,
        relatedAnxiety: Bool = false,
        relatedIllness: Bool = false,
        note: String = "",
        isSampleData: Bool? = nil,
        createdAt: Date = Date(),
        updatedAt: Date? = Date()
    ) {
        self.id = id
        self.startTime = startTime
        self.endTime = endTime
        // 有 endTime 时由 effectiveDurationMinutes 实时计算，不存 durationMinutes，避免两者矛盾。
        // durationMinutes 仅在没有 endTime（用户只填时长）时保存。
        self.durationMinutes = endTime == nil ? durationMinutes : nil
        self.sleepType = sleepType
        self.sleepQuality = sleepQuality
        self.wakeEnergy = wakeEnergy
        self.wakeMood = wakeMood
        self.preSleepStateJSON = StringArrayCoding.encode(preSleepState)
        self.afterWakeStateJSON = StringArrayCoding.encode(afterWakeState)
        self.relatedMedication = relatedMedication
        self.relatedAnxiety = relatedAnxiety
        self.relatedIllness = relatedIllness
        self.note = note
        self.isSampleData = isSampleData
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}

enum SleepSessionOptions {
    static let sleepTypes = ["夜间睡眠", "午睡", "白天补觉", "药后睡眠", "焦虑后恢复", "身体不适休息", "其他"]
    static let daytimeSleepTypes = ["午睡", "白天补觉", "药后睡眠", "焦虑后恢复", "身体不适休息"]
    static let preSleepStates = ["困倦", "焦虑", "情绪低落", "药后困", "感冒/身体不适", "头痛", "学习后疲劳", "无明显原因", "其他"]
    static let afterWakeStates = ["清醒", "仍然困", "头昏", "情绪好转", "焦虑下降", "焦虑仍在", "更疲惫", "启动困难", "其他"]

    static func isDaytimeSleepType(_ value: String) -> Bool {
        daytimeSleepTypes.contains(value)
    }
}
