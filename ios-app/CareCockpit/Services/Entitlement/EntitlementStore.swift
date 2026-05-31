import Foundation

// 商业化地基:记录首装时间与 grandfather 状态,全部走 UserDefaults,不碰 SwiftData schema。
// 沿用 ReminderSettingsStore 的 enum + 静态方法 + 可注入 defaults 模式,便于单测。
enum EntitlementStore {
    private static let installDateKey = "careCockpit.installDate.v1"
    private static let grandfatheredKey = "careCockpit.grandfathered.v1"
    private static let migrationRecoveredKey = "careCockpit.migrationRecovered.v1"
    private static let recoveredStorePathKey = "careCockpit.recoveredStorePath.v1"

    // 已存在则不覆盖,首次写入并返回。用于将来识别"商业化上线前安装"的老用户。
    @discardableResult
    static func recordInstallDateIfNeeded(now: Date = Date(), defaults: UserDefaults = .standard) -> Date {
        if let existing = installDate(defaults: defaults) {
            return existing
        }
        defaults.set(now.timeIntervalSince1970, forKey: installDateKey)
        return now
    }

    static func installDate(defaults: UserDefaults = .standard) -> Date? {
        guard defaults.object(forKey: installDateKey) != nil else { return nil }
        return Date(timeIntervalSince1970: defaults.double(forKey: installDateKey))
    }

    static func isGrandfathered(defaults: UserDefaults = .standard) -> Bool {
        defaults.bool(forKey: grandfatheredKey)
    }

    static func setGrandfathered(_ value: Bool, defaults: UserDefaults = .standard) {
        defaults.set(value, forKey: grandfatheredKey)
    }

    // 迁移恢复发生时由 ModelContainerFactory 置位,供设置页提示用户旧数据已备份的位置。
    static func recordMigrationRecovery(storePath: String?, defaults: UserDefaults = .standard) {
        defaults.set(true, forKey: migrationRecoveredKey)
        if let storePath {
            defaults.set(storePath, forKey: recoveredStorePathKey)
        }
    }

    static func didRecoverFromMigration(defaults: UserDefaults = .standard) -> Bool {
        defaults.bool(forKey: migrationRecoveredKey)
    }

    static func recoveredStorePath(defaults: UserDefaults = .standard) -> String? {
        defaults.string(forKey: recoveredStorePathKey)
    }

    static func clearMigrationRecovery(defaults: UserDefaults = .standard) {
        defaults.removeObject(forKey: migrationRecoveredKey)
        defaults.removeObject(forKey: recoveredStorePathKey)
    }
}
