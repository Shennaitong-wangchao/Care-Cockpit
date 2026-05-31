import Foundation
import SwiftData

// 睡眠记录来源：manual 手录 / healthImport 健康框架导入。
// 备份 JSON 用小写字符串原始值，双端对齐（见 WAVE0_CONTRACT §1.1）。
enum SleepSource: String, Codable, CaseIterable {
    case manual
    case healthImport

    // 解码未知/缺失值时回退到 manual，兼容旧数据与脏数据，避免整对象加载失败。
    static func decode(_ rawValue: String) -> SleepSource {
        SleepSource(rawValue: rawValue) ?? .manual
    }
}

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
    // 来源用私有 String 列存储 + 计算属性暴露枚举，缺失即取 manual（向后兼容旧库/旧备份）。
    // 声明级默认值是 SwiftData 轻量迁移给旧 store 补列的依据，不能只靠 init 默认值。
    private var sourceRawValue: String = SleepSource.manual.rawValue
    // 健康数据原始唯一 ID，作为导入去重键；手录为 nil。
    var externalId: String? = nil
    // 导入时间；手录为 nil。
    var importedAt: Date? = nil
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

    var source: SleepSource {
        get { SleepSource.decode(sourceRawValue) }
        set { sourceRawValue = newValue.rawValue }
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
        source: SleepSource = .manual,
        externalId: String? = nil,
        importedAt: Date? = nil,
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
        self.sourceRawValue = source.rawValue
        self.externalId = externalId
        self.importedAt = importedAt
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
