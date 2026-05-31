import XCTest
import SwiftData
@testable import CareCockpit

// Wave 3 备份 v6 兼容性测试：
// ① 旧 v5 备份（无 v6 新字段）能解码且新模型数组取空（R10 向后兼容）。
// ② v6 导出再导入字段无损（round-trip）：SafetyCard / EmergencyInfoCard / ExportProfile。
// ③ round-trip 经 apply 落库后字段仍在（用 ModelContainerFactory.schema 建 in-memory 容器，强引用住）。
final class BackupV6CompatibilityTests: XCTestCase {

    // MARK: - ① 旧 v5 备份解码（缺 v6 新字段 → 新模型数组取空）

    func testLegacyV5BackupDecodesWithEmptyNewModelArrays() throws {
        // 一份 v5 旧备份：含 v5 字段（tags / source / healthDataConsent），但完全没有 v6 新模型
        // （无 safetyCards / emergencyInfoCards / exportProfiles）。
        let json = """
        {
          "appName": "Care Cockpit",
          "backupVersion": 5,
          "exportedAt": "2025-01-01T00:00:00Z",
          "schemaVersion": 4,
          "dailyCheckIns": [{
            "id": "11111111-1111-1111-1111-111111111111",
            "date": "2025-01-01T08:00:00Z",
            "moodScore": 6,
            "anxietyScore": 4,
            "energyScore": 5,
            "sleepHours": 7,
            "sleepQuality": 6,
            "startupDifficulty": 5,
            "note": "v5 状态记录",
            "tags": ["考试周"],
            "createdAt": "2025-01-01T08:00:00Z"
          }],
          "anxietyEpisodes": [],
          "medicationLogs": [],
          "studyFrictionLogs": [],
          "sleepSessions": [],
          "appSettings": {
            "hasAcceptedDisclaimer": true,
            "isAppLockEnabled": false,
            "createdAt": "2025-01-01T00:00:00Z",
            "updatedAt": "2025-01-01T00:00:00Z"
          }
        }
        """

        let decoded = try BackupImportService.decodeBackup(from: Data(json.utf8))

        // v5 旧字段仍正确解码
        XCTAssertEqual(decoded.backupVersion, 5)
        XCTAssertEqual(decoded.dailyCheckIns.first?.tags, ["考试周"])

        // v6 新模型数组缺失即取空
        XCTAssertEqual(decoded.safetyCards, [])
        XCTAssertEqual(decoded.emergencyInfoCards, [])
        XCTAssertEqual(decoded.exportProfiles, [])
    }

    // MARK: - ② v6 round-trip（导出 → 导入，新模型字段无损）

    func testV6RoundTripPreservesNewModels() throws {
        let safetyCard = SafetyCard(
            title: "睡不着时",
            content: "起来喝口温水，做 4-7-8 呼吸，需要时联系家人。",
            triggerTags: ["失眠", "夜间"],
            sortOrder: 2
        )
        let emergencyCard = EmergencyInfoCard(
            medicalHistory: "焦虑障碍随访中",
            allergies: "青霉素",
            currentMedications: "按医嘱药物 1 片/晚",
            emergencyContactName: "家人",
            emergencyContactPhone: "13800000000"
        )
        let exportProfile = ExportProfile(
            audience: .doctor,
            redactionLevel: .strict,
            includedDataTypes: ["anxiety", "sleep", "medication"]
        )

        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil,
            safetyCards: [safetyCard],
            emergencyInfoCards: [emergencyCard],
            exportProfiles: [exportProfile],
            appBuildVersion: "test",
            deviceName: nil
        )

        let data = try BackupExportService.encode(backup)
        let decoded = try BackupImportService.decodeBackup(from: data)

        // 版本号已抬到 6 / schema 抬到 5
        XCTAssertEqual(decoded.backupVersion, 6)
        XCTAssertEqual(decoded.effectiveMetadata.schemaVersion, 5)

        // SafetyCard 无损
        let card = try XCTUnwrap(decoded.safetyCards.first)
        XCTAssertEqual(card.title, "睡不着时")
        XCTAssertEqual(card.triggerTags, ["失眠", "夜间"])
        XCTAssertEqual(card.sortOrder, 2)

        // EmergencyInfoCard 无损
        let emergency = try XCTUnwrap(decoded.emergencyInfoCards.first)
        XCTAssertEqual(emergency.allergies, "青霉素")
        XCTAssertEqual(emergency.emergencyContactPhone, "13800000000")

        // ExportProfile 无损（枚举走小写字符串）
        let profile = try XCTUnwrap(decoded.exportProfiles.first)
        XCTAssertEqual(profile.audience, .doctor)
        XCTAssertEqual(profile.redactionLevel, .strict)
        XCTAssertEqual(profile.includedDataTypes, ["anxiety", "sleep", "medication"])
    }

    // MARK: - 枚举：备份 JSON 用小写字符串 + 未知值兜底

    func testExportProfileEnumsEncodeAsLowercaseString() throws {
        let profile = ExportProfile(audience: .family, redactionLevel: .minimal)
        let dto = ExportProfileBackupDTO(profile)
        let text = String(decoding: try JSONEncoder().encode(dto), as: UTF8.self)
        XCTAssertTrue(text.contains("\"family\""))
        XCTAssertTrue(text.contains("\"minimal\""))
    }

    func testExportEnumsDecodeFallBackForUnknownValue() {
        XCTAssertEqual(ExportAudience.decode("doctor"), .doctor)
        XCTAssertEqual(ExportAudience.decode("bogus"), .myself)
        XCTAssertEqual(ExportAudience.decode(""), .myself)
        XCTAssertEqual(RedactionLevel.decode("strict"), .strict)
        XCTAssertEqual(RedactionLevel.decode("bogus"), .standard)
        XCTAssertEqual(RedactionLevel.decode(""), .standard)
    }

    // MARK: - ③ round-trip 落库后字段仍在（apply 经过 model 转换）

    @MainActor
    func testV6ImportPersistsNewModelsToStore() throws {
        let container = try makeContainer()
        let context = container.mainContext

        let safetyCard = SafetyCard(title: "考试前", content: "提前到场，慢呼吸。", triggerTags: ["考试"], sortOrder: 1)
        let emergencyCard = EmergencyInfoCard(medicalHistory: "随访中", allergies: "无", emergencyContactName: "家人")
        let exportProfile = ExportProfile(audience: .family, redactionLevel: .standard, includedDataTypes: ["sleep"])

        let backup = BackupExportService.makeBackup(
            checkIns: [],
            episodes: [],
            medications: [],
            frictions: [],
            settings: nil,
            safetyCards: [safetyCard],
            emergencyInfoCards: [emergencyCard],
            exportProfiles: [exportProfile],
            appBuildVersion: "test",
            deviceName: nil
        )
        let decoded = try BackupImportService.decodeBackup(from: BackupExportService.encode(backup))

        try BackupImportService.apply(
            decoded,
            mode: .replace,
            modelContext: context,
            existingCheckIns: [],
            existingEpisodes: [],
            existingMedications: [],
            existingFrictions: [],
            existingSleepSessions: [],
            existingMedicationItems: [],
            existingSettings: [],
            existingSafetyCards: [],
            existingEmergencyInfoCards: [],
            existingExportProfiles: [],
            allowAppLock: false
        )

        let cards = try context.fetch(FetchDescriptor<SafetyCard>())
        XCTAssertEqual(cards.count, 1)
        XCTAssertEqual(cards.first?.triggerTags, ["考试"])
        XCTAssertEqual(cards.first?.sortOrder, 1)

        let emergencies = try context.fetch(FetchDescriptor<EmergencyInfoCard>())
        XCTAssertEqual(emergencies.count, 1)
        XCTAssertEqual(emergencies.first?.medicalHistory, "随访中")

        let profiles = try context.fetch(FetchDescriptor<ExportProfile>())
        XCTAssertEqual(profiles.count, 1)
        XCTAssertEqual(profiles.first?.audience, .family)
        XCTAssertEqual(profiles.first?.includedDataTypes, ["sleep"])
    }

    // MARK: - merge 模式按 ID 去重，不重复插入

    @MainActor
    func testV6MergeSkipsExistingByID() throws {
        let container = try makeContainer()
        let context = container.mainContext

        let existing = SafetyCard(title: "已有卡", content: "原内容", sortOrder: 0)
        context.insert(existing)
        try context.save()

        // 备份里含同 ID 卡片 + 一张新卡片，merge 应只新增新卡片。
        let sameIDCard = SafetyCard(id: existing.id, title: "备份同 ID 卡", content: "备份内容")
        let newCard = SafetyCard(title: "新卡", content: "新内容")
        let backup = BackupExportService.makeBackup(
            checkIns: [], episodes: [], medications: [], frictions: [],
            settings: nil,
            safetyCards: [sameIDCard, newCard],
            appBuildVersion: "test",
            deviceName: nil
        )
        let decoded = try BackupImportService.decodeBackup(from: BackupExportService.encode(backup))

        try BackupImportService.apply(
            decoded,
            mode: .merge,
            modelContext: context,
            existingCheckIns: [],
            existingEpisodes: [],
            existingMedications: [],
            existingFrictions: [],
            existingSleepSessions: [],
            existingMedicationItems: [],
            existingSettings: [],
            existingSafetyCards: [existing],
            existingEmergencyInfoCards: [],
            existingExportProfiles: [],
            allowAppLock: false
        )

        let cards = try context.fetch(FetchDescriptor<SafetyCard>())
        // 原卡（1）+ 新卡（1）= 2；同 ID 卡被跳过，原内容不被覆盖。
        XCTAssertEqual(cards.count, 2)
        XCTAssertEqual(cards.first { $0.id == existing.id }?.content, "原内容")
    }

    // 用 ModelContainerFactory.schema 建 in-memory 容器（含 v6 新模型注册），保证 insert 不崩。
    @MainActor
    private func makeContainer() throws -> ModelContainer {
        let configuration = ModelConfiguration(schema: ModelContainerFactory.schema, isStoredInMemoryOnly: true)
        return try ModelContainer(for: ModelContainerFactory.schema, configurations: [configuration])
    }
}
