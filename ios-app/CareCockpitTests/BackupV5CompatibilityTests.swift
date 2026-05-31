import XCTest
import SwiftData
@testable import CareCockpit

// Wave 0 备份 v5 兼容性测试：
// ① 旧 v4 备份（无新字段）能解码且新字段取默认（R10 向后兼容）。
// ② v5 导出再导入字段无损（round-trip）。
final class BackupV5CompatibilityTests: XCTestCase {

    // MARK: - ① 旧 v4 备份解码（缺新字段 → 取默认）

    func testLegacyV4BackupDecodesWithDefaultsForNewFields() throws {
        // 一份硬编码的 v4 旧备份：含五类记录与设置，但完全没有 v5 新字段
        // （SleepSession 无 source/externalId/importedAt；各记录无 tags；AppSettings 无 healthDataConsent/featureFlags）。
        let json = """
        {
          "appName": "Care Cockpit",
          "backupVersion": 4,
          "exportedAt": "2024-01-01T00:00:00Z",
          "schemaVersion": 3,
          "dailyCheckIns": [{
            "id": "11111111-1111-1111-1111-111111111111",
            "date": "2024-01-01T08:00:00Z",
            "moodScore": 6,
            "anxietyScore": 4,
            "energyScore": 5,
            "sleepHours": 7,
            "sleepQuality": 6,
            "startupDifficulty": 5,
            "note": "v4 状态记录",
            "createdAt": "2024-01-01T08:00:00Z"
          }],
          "anxietyEpisodes": [{
            "id": "22222222-2222-2222-2222-222222222222",
            "startTime": "2024-01-01T10:00:00Z",
            "intensity": 7,
            "symptoms": ["心慌"],
            "triggers": ["考试"],
            "copingActions": ["深呼吸"],
            "medicationTaken": false,
            "note": "v4 发作记录",
            "createdAt": "2024-01-01T10:00:00Z"
          }],
          "medicationLogs": [{
            "id": "33333333-3333-3333-3333-333333333333",
            "time": "2024-01-01T12:00:00Z",
            "medicineName": "按医嘱药物",
            "doseText": "按医嘱",
            "reason": "医生安排",
            "sedationLevel": 1,
            "sideEffects": ["口干"],
            "note": "v4 用药记录",
            "createdAt": "2024-01-01T12:00:00Z"
          }],
          "studyFrictionLogs": [],
          "sleepSessions": [{
            "id": "44444444-4444-4444-4444-444444444444",
            "startTime": "2024-01-01T23:00:00Z",
            "endTime": "2024-01-02T07:00:00Z",
            "sleepType": "夜间睡眠",
            "sleepQuality": 6,
            "wakeEnergy": 5,
            "wakeMood": 5,
            "preSleepState": ["困倦"],
            "afterWakeState": ["清醒"],
            "relatedMedication": false,
            "relatedAnxiety": false,
            "relatedIllness": false,
            "note": "v4 睡眠记录",
            "createdAt": "2024-01-02T07:00:00Z"
          }],
          "appSettings": {
            "hasAcceptedDisclaimer": true,
            "isAppLockEnabled": false,
            "createdAt": "2024-01-01T00:00:00Z",
            "updatedAt": "2024-01-01T00:00:00Z"
          }
        }
        """

        let decoded = try BackupImportService.decodeBackup(from: Data(json.utf8))

        // 五类记录数量正确
        XCTAssertEqual(decoded.dailyCheckIns.count, 1)
        XCTAssertEqual(decoded.anxietyEpisodes.count, 1)
        XCTAssertEqual(decoded.medicationLogs.count, 1)
        XCTAssertEqual(decoded.sleepSessions.count, 1)

        // SleepSession 新字段取默认
        let sleep = try XCTUnwrap(decoded.sleepSessions.first)
        XCTAssertEqual(sleep.source, .manual)
        XCTAssertNil(sleep.externalId)
        XCTAssertNil(sleep.importedAt)
        // 旧字段仍正确解码
        XCTAssertEqual(sleep.note, "v4 睡眠记录")
        XCTAssertEqual(sleep.preSleepState, ["困倦"])

        // tags 新字段全部取空数组
        XCTAssertEqual(decoded.dailyCheckIns.first?.tags, [])
        XCTAssertEqual(decoded.anxietyEpisodes.first?.tags, [])
        XCTAssertEqual(decoded.medicationLogs.first?.tags, [])
        // 旧字段仍正确
        XCTAssertEqual(decoded.anxietyEpisodes.first?.symptoms, ["心慌"])
        XCTAssertEqual(decoded.medicationLogs.first?.sideEffects, ["口干"])

        // AppSettings 新字段取默认（健康同意全关、灰度为空）
        let settings = try XCTUnwrap(decoded.appSettings)
        XCTAssertEqual(settings.healthDataConsent, .allDisabled)
        XCTAssertFalse(settings.healthDataConsent.sleep)
        XCTAssertFalse(settings.healthDataConsent.heartRate)
        XCTAssertFalse(settings.healthDataConsent.hrv)
        XCTAssertEqual(settings.featureFlags, [])
        XCTAssertTrue(settings.hasAcceptedDisclaimer)
    }

    // MARK: - ② v5 round-trip（导出 → 导入，字段无损）

    func testV5RoundTripPreservesNewFields() throws {
        let checkIn = DailyCheckIn(note: "v5 状态", tags: ["焦虑日", "考试周"])
        let episode = AnxietyEpisode(
            intensity: 8,
            symptoms: ["心慌"],
            triggers: ["考试"],
            note: "v5 发作",
            tags: ["重要"]
        )
        let medication = MedicationLog(medicineName: "按医嘱药物", note: "v5 用药", tags: ["晚间"])
        let importedSleep = SleepSession(
            startTime: Date(timeIntervalSince1970: 1_700_000_000),
            endTime: Date(timeIntervalSince1970: 1_700_028_800),
            sleepType: "夜间睡眠",
            note: "v5 导入睡眠",
            source: .healthImport,
            externalId: "health-ext-id-001",
            importedAt: Date(timeIntervalSince1970: 1_700_030_000)
        )
        let settings = AppSettings(
            hasAcceptedDisclaimer: true,
            healthDataConsent: HealthDataConsent(sleep: true, heartRate: false, hrv: true),
            featureFlags: ["insightTimeline", "tagsExplorer"]
        )

        let backup = BackupExportService.makeBackup(
            checkIns: [checkIn],
            episodes: [episode],
            medications: [medication],
            frictions: [],
            sleepSessions: [importedSleep],
            settings: settings,
            appBuildVersion: "test",
            deviceName: nil
        )

        let data = try BackupExportService.encode(backup)
        let decoded = try BackupImportService.decodeBackup(from: data)

        // 导出始终打当前版本号：Wave 3 后为 backupVersion 6 / schemaVersion 5。
        XCTAssertEqual(decoded.backupVersion, 6)
        XCTAssertEqual(decoded.effectiveMetadata.schemaVersion, 5)

        // tags 无损
        XCTAssertEqual(decoded.dailyCheckIns.first?.tags, ["焦虑日", "考试周"])
        XCTAssertEqual(decoded.anxietyEpisodes.first?.tags, ["重要"])
        XCTAssertEqual(decoded.medicationLogs.first?.tags, ["晚间"])

        // SleepSession 来源字段无损
        let sleep = try XCTUnwrap(decoded.sleepSessions.first)
        XCTAssertEqual(sleep.source, .healthImport)
        XCTAssertEqual(sleep.externalId, "health-ext-id-001")
        XCTAssertEqual(sleep.importedAt, Date(timeIntervalSince1970: 1_700_030_000))

        // AppSettings 新字段无损
        let decodedSettings = try XCTUnwrap(decoded.appSettings)
        XCTAssertEqual(decodedSettings.healthDataConsent, HealthDataConsent(sleep: true, heartRate: false, hrv: true))
        XCTAssertEqual(decodedSettings.featureFlags, ["insightTimeline", "tagsExplorer"])
    }

    // MARK: - source 枚举：备份 JSON 用小写字符串

    func testSleepSourceEncodesAsLowercaseString() throws {
        let session = SleepSession(source: .healthImport, externalId: "x")
        let dto = SleepSessionBackupDTO(session)
        let data = try JSONEncoder().encode(dto)
        let text = String(decoding: data, as: UTF8.self)
        XCTAssertTrue(text.contains("\"healthImport\""))
    }

    func testSleepSourceDecodeFallsBackToManualForUnknownValue() {
        XCTAssertEqual(SleepSource.decode("manual"), .manual)
        XCTAssertEqual(SleepSource.decode("healthImport"), .healthImport)
        // 未知/脏值兜底为 manual，不崩。
        XCTAssertEqual(SleepSource.decode("bogus"), .manual)
        XCTAssertEqual(SleepSource.decode(""), .manual)
    }

    // MARK: - ③ round-trip 落库后字段仍在（apply 经过 model 转换）

    @MainActor
    func testV5ImportPersistsNewFieldsToModels() throws {
        let container = try makeContainer()
        let context = container.mainContext

        let importedSleep = SleepSession(
            startTime: Date(timeIntervalSince1970: 1_700_000_000),
            endTime: Date(timeIntervalSince1970: 1_700_028_800),
            source: .healthImport,
            externalId: "ext-42",
            importedAt: Date(timeIntervalSince1970: 1_700_030_000)
        )
        let checkIn = DailyCheckIn(note: "落库", tags: ["标签A"])
        let settings = AppSettings(
            hasAcceptedDisclaimer: true,
            healthDataConsent: HealthDataConsent(sleep: true),
            featureFlags: ["flagX"]
        )

        let backup = BackupExportService.makeBackup(
            checkIns: [checkIn],
            episodes: [],
            medications: [],
            frictions: [],
            sleepSessions: [importedSleep],
            settings: settings,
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
            allowAppLock: false
        )

        let sleeps = try context.fetch(FetchDescriptor<SleepSession>())
        XCTAssertEqual(sleeps.count, 1)
        XCTAssertEqual(sleeps.first?.source, .healthImport)
        XCTAssertEqual(sleeps.first?.externalId, "ext-42")
        XCTAssertEqual(sleeps.first?.importedAt, Date(timeIntervalSince1970: 1_700_030_000))

        let checkIns = try context.fetch(FetchDescriptor<DailyCheckIn>())
        XCTAssertEqual(checkIns.first?.tags, ["标签A"])

        let restoredSettings = try context.fetch(FetchDescriptor<AppSettings>())
        XCTAssertEqual(restoredSettings.first?.healthDataConsent.sleep, true)
        XCTAssertEqual(restoredSettings.first?.featureFlags, ["flagX"])
    }

    @MainActor
    private func makeContainer() throws -> ModelContainer {
        let schema = Schema([
            DailyCheckIn.self,
            AnxietyEpisode.self,
            MedicationLog.self,
            MedicationItem.self,
            DoseChange.self,
            StudyFrictionLog.self,
            SleepSession.self,
            AppSettings.self
        ])
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: true)
        return try ModelContainer(for: schema, configurations: [configuration])
    }
}
