import Foundation
import SwiftData

// MARK: - RecordTemplate（A8 模板与一键复用 / 契约 WS-4.5）
// 把高频记录（如固定的睡前用药、典型发作组合）存成模板，新建表单时一键带出预填值。
// 首版不进备份（契约明示「可不进备份」）：本模型不写入 BackupDTO，仅本机持久化。
// 设计：模型只存「类型 + 名称 + 负载 JSON」，负载语义由纯结构体 RecordTemplatePayload 承载，
//       便于单测编解码与「带出」逻辑，模型本身保持瘦。

// 模板对应的记录类型。原始值用小写英文，预留双端对齐口径（与 SleepSource 风格一致）。
enum RecordTemplateKind: String, Codable, CaseIterable {
    case medication      // 用药记录
    case anxietyEpisode  // 焦虑/惊恐发作

    // 解码未知/缺失值回退到 medication（最常被模板化的类型），避免脏数据导致整对象加载失败。
    static func decode(_ rawValue: String) -> RecordTemplateKind {
        RecordTemplateKind(rawValue: rawValue) ?? .medication
    }

    var displayName: String {
        switch self {
        case .medication: return "用药记录"
        case .anxietyEpisode: return "焦虑发作"
        }
    }
}

// 模板负载：跨记录类型的可选字段并集，按 kind 取用对应字段。
// 纯 Codable 结构体，逐字段 decodeIfPresent 兜底，向后兼容将来新增字段。
struct RecordTemplatePayload: Codable, Equatable {
    // 用药相关
    var medicineName: String?
    var doseText: String?
    var reason: String?
    var sideEffects: [String]?
    // 焦虑相关
    var intensity: Int?
    var symptoms: [String]?
    var triggers: [String]?
    var copingActions: [String]?
    // 通用
    var note: String?
    var tags: [String]?

    init(
        medicineName: String? = nil,
        doseText: String? = nil,
        reason: String? = nil,
        sideEffects: [String]? = nil,
        intensity: Int? = nil,
        symptoms: [String]? = nil,
        triggers: [String]? = nil,
        copingActions: [String]? = nil,
        note: String? = nil,
        tags: [String]? = nil
    ) {
        self.medicineName = medicineName
        self.doseText = doseText
        self.reason = reason
        self.sideEffects = sideEffects
        self.intensity = intensity
        self.symptoms = symptoms
        self.triggers = triggers
        self.copingActions = copingActions
        self.note = note
        self.tags = tags
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        medicineName = try c.decodeIfPresent(String.self, forKey: .medicineName)
        doseText = try c.decodeIfPresent(String.self, forKey: .doseText)
        reason = try c.decodeIfPresent(String.self, forKey: .reason)
        sideEffects = try c.decodeIfPresent([String].self, forKey: .sideEffects)
        intensity = try c.decodeIfPresent(Int.self, forKey: .intensity)
        symptoms = try c.decodeIfPresent([String].self, forKey: .symptoms)
        triggers = try c.decodeIfPresent([String].self, forKey: .triggers)
        copingActions = try c.decodeIfPresent([String].self, forKey: .copingActions)
        note = try c.decodeIfPresent(String.self, forKey: .note)
        tags = try c.decodeIfPresent([String].self, forKey: .tags)
    }
}

// 负载 <-> JSON 字符串列的编解码，解码失败回退到空负载，避免脏数据导致对象加载崩溃。
enum RecordTemplatePayloadCoding {
    static func decode(_ value: String) -> RecordTemplatePayload {
        guard !value.isEmpty, let data = value.data(using: .utf8) else { return RecordTemplatePayload() }
        do {
            return try JSONDecoder().decode(RecordTemplatePayload.self, from: data)
        } catch {
            // 脏数据回退到空负载，不崩。用 assertionFailure 会在 Debug/测试构建直接 trap，
            // 反而违背「容错加载」初衷，故只静默回退（生产同样安全）。
            return RecordTemplatePayload()
        }
    }

    static func encode(_ payload: RecordTemplatePayload) -> String {
        guard
            let data = try? JSONEncoder().encode(payload),
            let string = String(data: data, encoding: .utf8)
        else {
            return "{}"
        }
        return string
    }
}

@Model
final class RecordTemplate {
    @Attribute(.unique) var id: UUID
    var name: String
    // 类型用私有 String 列存 + 计算属性暴露枚举，缺失即取 medication（向后兼容）。
    private var kindRawValue: String = RecordTemplateKind.medication.rawValue
    // 预填负载用私有 JSON 字符串列存 + 计算属性暴露结构体，缺失即取空负载。
    private var payloadJSON: String = "{}"
    var sortOrder: Int
    var createdAt: Date
    var updatedAt: Date?

    var kind: RecordTemplateKind {
        get { RecordTemplateKind.decode(kindRawValue) }
        set { kindRawValue = newValue.rawValue }
    }

    var payload: RecordTemplatePayload {
        get { RecordTemplatePayloadCoding.decode(payloadJSON) }
        set { payloadJSON = RecordTemplatePayloadCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        name: String = "",
        kind: RecordTemplateKind = .medication,
        payload: RecordTemplatePayload = RecordTemplatePayload(),
        sortOrder: Int = 0,
        createdAt: Date = Date(),
        updatedAt: Date? = Date()
    ) {
        self.id = id
        self.name = name
        self.kindRawValue = kind.rawValue
        self.payloadJSON = RecordTemplatePayloadCoding.encode(payload)
        self.sortOrder = sortOrder
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
