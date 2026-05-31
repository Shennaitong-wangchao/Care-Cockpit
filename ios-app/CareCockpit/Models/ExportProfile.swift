import Foundation
import SwiftData

// 导出受众（服务 C4 多受众导出）：医生 / 家长 / 自己。
// 备份 JSON 用小写英文原始值，双端对齐（与 SleepSource 同范式）。
enum ExportAudience: String, Codable, CaseIterable {
    case doctor
    case family
    case myself

    // 解码未知/缺失值时回退到 myself（最保守、信息最全的本人视角），兼容旧/脏数据，避免整对象加载失败。
    static func decode(_ rawValue: String) -> ExportAudience {
        ExportAudience(rawValue: rawValue) ?? .myself
    }

    var displayName: String {
        switch self {
        case .doctor: return "医生"
        case .family: return "家长"
        case .myself: return "自己"
        }
    }
}

// 脱敏档位（服务 C4）：三档，对应不同的 ExportRedactionOptions 组合（具体映射在 Service 层）。
// minimal 不脱敏（自己看）/ standard 适度脱敏（家长）/ strict 最强脱敏（对外分享）。
enum RedactionLevel: String, Codable, CaseIterable {
    case minimal
    case standard
    case strict

    // 解码未知/缺失值时回退到 standard（中间档最安全），兼容旧/脏数据。
    static func decode(_ rawValue: String) -> RedactionLevel {
        RedactionLevel(rawValue: rawValue) ?? .standard
    }

    var displayName: String {
        switch self {
        case .minimal: return "不脱敏"
        case .standard: return "适度脱敏"
        case .strict: return "最强脱敏"
        }
    }
}

// 多受众导出档案（服务 C4）：把「给谁看 + 脱敏到什么程度 + 带哪些数据」存成可复用的配置，
// 驱动 AD4 插件化导出管线。完全本地；备份需含 ExportProfile。
@Model
final class ExportProfile {
    @Attribute(.unique) var id: UUID
    // 受众用私有 String 列存储 + 计算属性暴露枚举，缺失即取 myself（向后兼容旧库/旧备份）。
    // 声明级默认值是 SwiftData 轻量迁移给旧 store 补列的依据，不能只靠 init 默认值。
    private var audienceRawValue: String = ExportAudience.myself.rawValue
    // 脱敏档位同样用私有 String 列存储 + 计算属性暴露，缺失即取 standard。
    private var redactionLevelRawValue: String = RedactionLevel.standard.rawValue
    // 包含的数据类型标识（如 "anxiety"/"sleep"/"medication"），私有 JSON 列 + StringArrayCoding，缺失即取 []。
    private var includedDataTypesJSON: String = "[]"
    var createdAt: Date

    var audience: ExportAudience {
        get { ExportAudience.decode(audienceRawValue) }
        set { audienceRawValue = newValue.rawValue }
    }

    var redactionLevel: RedactionLevel {
        get { RedactionLevel.decode(redactionLevelRawValue) }
        set { redactionLevelRawValue = newValue.rawValue }
    }

    var includedDataTypes: [String] {
        get { StringArrayCoding.decode(includedDataTypesJSON) }
        set { includedDataTypesJSON = StringArrayCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        audience: ExportAudience = .myself,
        redactionLevel: RedactionLevel = .standard,
        includedDataTypes: [String] = [],
        createdAt: Date = Date()
    ) {
        self.id = id
        self.audienceRawValue = audience.rawValue
        self.redactionLevelRawValue = redactionLevel.rawValue
        self.includedDataTypesJSON = StringArrayCoding.encode(includedDataTypes)
        self.createdAt = createdAt
    }
}
