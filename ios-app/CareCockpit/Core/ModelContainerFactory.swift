import Foundation
import SwiftData

// 把 SwiftData 容器创建从 @main 里抽出,并把"迁移失败裸崩"改成可恢复路径。
// 背景:本地优先 App 无后端兜底,迁移失败若直接 fatalError 会 crash loop,
// 用户体感等同"数据全丢"。这里在失败时先把旧 store 文件移到带时间戳的备份位,
// 再用空 store 重建,保证 App 能启动且旧数据文件不被覆盖,留待用户找回/导出。
enum ModelContainerFactory {
    static let schema = Schema([
        DailyCheckIn.self,
        AnxietyEpisode.self,
        MedicationLog.self,
        MedicationItem.self,
        DoseChange.self,
        StudyFrictionLog.self,
        SleepSession.self,
        AppSettings.self,
        // Wave 3 新模型：必须注册进 schema，否则 insert 会崩（Wave 1 教训）。
        SafetyCard.self,
        EmergencyInfoCard.self,
        ExportProfile.self,
        // Wave 4 新模型（A8 模板复用）：注册进 schema，否则 insert 会崩。首版不进备份。
        RecordTemplate.self
    ])

    static func makeContainer(defaults: UserDefaults = .standard) -> ModelContainer {
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: false)

        do {
            return try ModelContainer(for: schema, configurations: [configuration])
        } catch {
            // 正常路径失败:大概率是 schema 迁移不兼容。走恢复路径而不是裸崩。
            return recoverByQuarantiningStore(configuration: configuration, defaults: defaults, originalError: error)
        }
    }

    // 把现有 store 文件移到隔离备份位,然后用全新空 store 重建容器。
    private static func recoverByQuarantiningStore(
        configuration: ModelConfiguration,
        defaults: UserDefaults,
        originalError: Error
    ) -> ModelContainer {
        let quarantinedPath = quarantineExistingStore(at: configuration.url)
        EntitlementStore.recordMigrationRecovery(storePath: quarantinedPath, defaults: defaults)

        do {
            return try ModelContainer(for: schema, configurations: [configuration])
        } catch {
            // 连空 store 都建不起来属于极端环境问题(磁盘/权限),此时才兜底崩溃。
            fatalError("Unable to create SwiftData container after recovery. original: \(originalError), retry: \(error)")
        }
    }

    // 把 store 主文件及其 -wal / -shm 旁文件一起移到带时间戳的 Recovered 目录。
    // 返回隔离目录路径(供 UI 提示),失败返回 nil。
    private static func quarantineExistingStore(at storeURL: URL) -> String? {
        let fileManager = FileManager.default
        guard fileManager.fileExists(atPath: storeURL.path) else { return nil }

        let timestamp = ISO8601DateFormatter().string(from: Date())
            .replacingOccurrences(of: ":", with: "-")
        let recoveryDir = storeURL
            .deletingLastPathComponent()
            .appendingPathComponent("RecoveredStores", isDirectory: true)
            .appendingPathComponent(timestamp, isDirectory: true)

        do {
            try fileManager.createDirectory(at: recoveryDir, withIntermediateDirectories: true)
            let storeName = storeURL.lastPathComponent
            // SwiftData/SQLite 的三件套:主文件 + WAL + SHM,一起搬走才干净。
            for suffix in ["", "-wal", "-shm"] {
                let source = storeURL.deletingLastPathComponent()
                    .appendingPathComponent(storeName + suffix)
                guard fileManager.fileExists(atPath: source.path) else { continue }
                let destination = recoveryDir.appendingPathComponent(storeName + suffix)
                try fileManager.moveItem(at: source, to: destination)
            }
            return recoveryDir.path
        } catch {
            assertionFailure("Failed to quarantine store for recovery: \(error)")
            return nil
        }
    }
}
