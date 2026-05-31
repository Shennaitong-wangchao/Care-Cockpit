import Foundation
import SwiftData

// 健康数据各类型的用户同意开关（服务 A1/A2，守 R1：默认全关、显式开启）。
// 解码时逐字段 decodeIfPresent 取默认 false，兼容旧备份缺字段或将来新增字段。
struct HealthDataConsent: Codable, Equatable {
    var sleep: Bool
    var heartRate: Bool
    var hrv: Bool

    init(sleep: Bool = false, heartRate: Bool = false, hrv: Bool = false) {
        self.sleep = sleep
        self.heartRate = heartRate
        self.hrv = hrv
    }

    private enum CodingKeys: String, CodingKey {
        case sleep
        case heartRate
        case hrv
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        sleep = try container.decodeIfPresent(Bool.self, forKey: .sleep) ?? false
        heartRate = try container.decodeIfPresent(Bool.self, forKey: .heartRate) ?? false
        hrv = try container.decodeIfPresent(Bool.self, forKey: .hrv) ?? false
    }

    // 默认全关，作为缺省/解码失败的兜底。
    static let allDisabled = HealthDataConsent()
}

// HealthDataConsent <-> JSON 字符串列的编解码，解码失败回退到全关，避免脏数据导致对象加载崩溃。
enum HealthDataConsentCoding {
    static func decode(_ value: String) -> HealthDataConsent {
        if value.isEmpty { return .allDisabled }
        guard let data = value.data(using: .utf8) else { return .allDisabled }
        do {
            return try JSONDecoder().decode(HealthDataConsent.self, from: data)
        } catch {
            assertionFailure("HealthDataConsentCoding decode failed for value: \(value), error: \(error)")
            return .allDisabled
        }
    }

    static func encode(_ consent: HealthDataConsent) -> String {
        guard
            let data = try? JSONEncoder().encode(consent),
            let string = String(data: data, encoding: .utf8)
        else {
            return "{}"
        }
        return string
    }
}

@Model
final class AppSettings {
    @Attribute(.unique) var id: UUID
    var emergencyContactName: String?
    var emergencyContactPhone: String?
    var doctorNote: String?
    var hasAcceptedDisclaimer: Bool
    var isAppLockEnabled: Bool?
    // 健康数据同意开关用私有 JSON 字符串列存 + 计算属性暴露，缺失即取全关（向后兼容旧库/旧备份）。
    // 声明级默认值供 SwiftData 轻量迁移给旧 store 补列，不能只靠 init 默认值。
    private var healthDataConsentJSON: String = "{}"
    // 已开启的灰度模块标识（AD5），私有 JSON 列 + StringArrayCoding，缺失即取 []。
    private var featureFlagsJSON: String = "[]"
    var createdAt: Date
    var updatedAt: Date

    var healthDataConsent: HealthDataConsent {
        get { HealthDataConsentCoding.decode(healthDataConsentJSON) }
        set { healthDataConsentJSON = HealthDataConsentCoding.encode(newValue) }
    }

    var featureFlags: [String] {
        get { StringArrayCoding.decode(featureFlagsJSON) }
        set { featureFlagsJSON = StringArrayCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        emergencyContactName: String? = nil,
        emergencyContactPhone: String? = nil,
        doctorNote: String? = nil,
        hasAcceptedDisclaimer: Bool = false,
        isAppLockEnabled: Bool? = false,
        healthDataConsent: HealthDataConsent = .allDisabled,
        featureFlags: [String] = [],
        createdAt: Date = Date(),
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.emergencyContactName = emergencyContactName
        self.emergencyContactPhone = emergencyContactPhone
        self.doctorNote = doctorNote
        self.hasAcceptedDisclaimer = hasAcceptedDisclaimer
        self.isAppLockEnabled = isAppLockEnabled
        self.healthDataConsentJSON = HealthDataConsentCoding.encode(healthDataConsent)
        self.featureFlagsJSON = StringArrayCoding.encode(featureFlags)
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
