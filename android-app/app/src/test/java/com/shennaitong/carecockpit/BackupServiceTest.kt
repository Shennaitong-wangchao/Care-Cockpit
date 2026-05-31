package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.data.backup.BackupExportService
import com.shennaitong.carecockpit.data.backup.BackupImportError
import com.shennaitong.carecockpit.data.backup.BackupImportMode
import com.shennaitong.carecockpit.data.backup.BackupImportService
import com.shennaitong.carecockpit.data.backup.BackupMappers
import com.shennaitong.carecockpit.data.backup.CareCockpitBackupDTO
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.DoseChange
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.sampledata.SampleDataService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.UUID

// 迁移自 iOS CareCockpitTests/BackupServiceTests.swift。
// 验证 data.backup 的 BackupExportService / BackupImportService：
// encode/decode round-trip、validate（版本/AppName/重复 ID/无内容）、preflight 统计与去重计数、
// apply 在 merge/replace 下的去重与恢复行为，以及损坏文件/旧版本兼容。
//
// 与 iOS 的两点结构差异（行为等价）：
//  1) iOS encode 返回 Data，Kotlin 返回 String，decodeBackup 直接吃 String。
//  2) iOS apply 直接写 ModelContext，Kotlin apply 是纯逻辑、返回 BackupApplyResult，
//     由 Repository 负责落库。因此「去重 / 校验失败不落库」改为断言返回结果或抛错，
//     不依赖 SwiftData/Robolectric，全部为纯 JVM 单测。
class BackupServiceTest {

    // 对应 iOS testEmptyBackupCanEncodeButImportRejectsNoContent。
    // 空备份可以编码，但 decode 时 validate 判定无可导入内容 → noImportableContent。
    @Test
    fun testEmptyBackupCanEncodeButImportRejectsNoContent() {
        val backup = BackupExportService.makeBackup(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )

        val jsonText = BackupExportService.encode(backup)

        assertThrows(BackupImportError.NoImportableContent::class.java) {
            BackupImportService.decodeBackup(jsonText)
        }
    }

    // 对应 iOS testNonEmptyBackupCanEncodeAndDecode。
    // 含各类记录与设置的备份 round-trip 后字段逐一保留。
    @Test
    fun testNonEmptyBackupCanEncodeAndDecode() {
        val backup = BackupExportService.makeBackup(
            checkIns = listOf(DailyCheckIn(anxietyScore = 6, note = "今日记录")),
            episodes = listOf(AnxietyEpisode(intensity = 8, symptoms = listOf("心慌"), triggers = listOf("学习"))),
            medications = listOf(MedicationLog(medicineName = "按医嘱药物", doseText = "按医嘱")),
            frictions = listOf(StudyFrictionLog(subject = "数学", plannedTask = "一小节", frictionTypes = listOf("任务太大"))),
            settings = AppSettings(hasAcceptedDisclaimer = true),
            safetyPlan = SafetyPlanDTO(emergencyContactName = "家人"),
            reminderSettings = ReminderSettingsDTO(isDailyCheckInEnabled = true),
            appBuildVersion = "test",
            deviceName = null
        )

        val jsonText = BackupExportService.encode(backup)
        val decoded = BackupImportService.decodeBackup(jsonText)

        assertEquals(4, decoded.totalRecordCount)
        assertEquals("今日记录", decoded.dailyCheckIns.first().note)
        assertEquals(listOf("心慌"), decoded.anxietyEpisodes.first().symptoms)
        assertEquals("按医嘱", decoded.medicationLogs.first().doseText)
        assertEquals(listOf("任务太大"), decoded.studyFrictionLogs.first().frictionTypes)
        assertEquals("家人", decoded.safetyPlan?.emergencyContactName)
        assertEquals(true, decoded.reminderSettings?.isDailyCheckInEnabled)
    }

    // 对应 iOS testBackupVersionIsCurrent。当前备份版本为 6（Wave 3 抬升），metadata 同步且记录计数正确。
    @Test
    fun testBackupVersionIsCurrent() {
        val backup = BackupExportService.makeBackup(
            checkIns = listOf(DailyCheckIn()),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )

        assertEquals(AppConstants.BACKUP_VERSION, backup.backupVersion)
        assertEquals(AppConstants.BACKUP_VERSION, backup.effectiveMetadata.backupVersion)
        assertEquals(AppConstants.SCHEMA_VERSION, backup.effectiveMetadata.schemaVersion)
        assertEquals(1, backup.effectiveMetadata.recordCounts.dailyCheckIns)
    }

    // 对应 iOS testBackupDTOSupportsSleepSessions。睡眠记录可编码/解码，计数正确。
    // iOS Date(timeIntervalSince1970:) → Instant.ofEpochSecond；1700000000~1700003600 跨 3600 秒。
    @Test
    fun testBackupDTOSupportsSleepSessions() {
        val session = SleepSession(
            startTime = Instant.ofEpochSecond(1_700_000_000),
            endTime = Instant.ofEpochSecond(1_700_003_600),
            sleepType = "午睡"
        )
        val backup = BackupExportService.makeBackup(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            sleepSessions = listOf(session),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )

        val decoded = BackupImportService.decodeBackup(BackupExportService.encode(backup))

        assertEquals(1, decoded.sleepSessions.size)
        assertEquals(1, decoded.totalRecordCount)
        assertEquals(1, decoded.effectiveMetadata.recordCounts.sleepSessions)
    }

    // 对应 iOS testOldBackupWithoutSleepSessionsImportsAsEmptyArray。
    // 旧版（v2，无 sleepSessions/metadata）解码后 sleepSessions 走默认空列表，计数为 0。
    @Test
    fun testOldBackupWithoutSleepSessionsImportsAsEmptyArray() {
        val json = """
            {
              "appName": "Care Cockpit",
              "backupVersion": 2,
              "exportedAt": "2023-11-14T22:13:20Z",
              "schemaVersion": 1,
              "recordCounts": {
                "dailyCheckIns": 1,
                "anxietyEpisodes": 0,
                "medicationLogs": 0,
                "studyFrictionLogs": 0
              },
              "dailyCheckIns": [{
                "id": "11111111-1111-1111-1111-111111111111",
                "date": "2023-11-14T22:13:20Z",
                "moodScore": 5,
                "anxietyScore": 5,
                "energyScore": 5,
                "sleepHours": 7,
                "sleepQuality": 5,
                "startupDifficulty": 5,
                "note": "旧备份",
                "createdAt": "2023-11-14T22:13:20Z"
              }],
              "anxietyEpisodes": [],
              "medicationLogs": [],
              "studyFrictionLogs": []
            }
        """.trimIndent()

        val decoded = BackupImportService.decodeBackup(json)

        assertEquals(1, decoded.dailyCheckIns.size)
        assertEquals(0, decoded.sleepSessions.size)
        assertEquals(0, decoded.effectiveMetadata.recordCounts.sleepSessions)
    }

    // 对应 iOS testBackupDTOSupportsMedicationItemsWithDoseHistory。
    // 药房菜单项可编码/解码；dose 历史按 changedAt 升序保留（toDTO 走 sortedDoseHistory）。
    @Test
    fun testBackupDTOSupportsMedicationItemsWithDoseHistory() {
        val item = MedicationItem(
            name = "劳拉西泮",
            currentDose = "0.5片",
            doseChanges = listOf(
                DoseChange(dose = "1片", changedAt = Instant.ofEpochSecond(1_700_000_000)),
                DoseChange(dose = "0.5片", changedAt = Instant.ofEpochSecond(1_700_086_400))
            )
        )
        val backup = BackupExportService.makeBackup(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            medicationItems = listOf(item),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )

        val decoded = BackupImportService.decodeBackup(BackupExportService.encode(backup))

        assertEquals(1, decoded.medicationItems.size)
        assertEquals(1, decoded.totalRecordCount)
        assertEquals(1, decoded.effectiveMetadata.recordCounts.medicationItems)
        assertEquals("劳拉西泮", decoded.medicationItems.first().name)
        assertEquals("0.5片", decoded.medicationItems.first().currentDose)
        // dose 历史按时间升序保留。
        assertEquals(listOf("1片", "0.5片"), decoded.medicationItems.first().doseChanges.map { it.dose })
    }

    // 对应 iOS testOldBackupWithoutMedicationItemsImportsAsEmptyArray。
    // 旧版（v3，无 medicationItems）解码后 medicationItems 走默认空列表，计数为 0。
    @Test
    fun testOldBackupWithoutMedicationItemsImportsAsEmptyArray() {
        val json = """
            {
              "appName": "Care Cockpit",
              "backupVersion": 3,
              "exportedAt": "2023-11-14T22:13:20Z",
              "schemaVersion": 2,
              "dailyCheckIns": [{
                "id": "22222222-2222-2222-2222-222222222222",
                "date": "2023-11-14T22:13:20Z",
                "moodScore": 5,
                "anxietyScore": 5,
                "energyScore": 5,
                "sleepHours": 7,
                "sleepQuality": 5,
                "startupDifficulty": 5,
                "note": "无药房菜单的旧备份",
                "createdAt": "2023-11-14T22:13:20Z"
              }],
              "anxietyEpisodes": [],
              "medicationLogs": [],
              "studyFrictionLogs": []
            }
        """.trimIndent()

        val decoded = BackupImportService.decodeBackup(json)

        assertEquals(1, decoded.dailyCheckIns.size)
        assertEquals(0, decoded.medicationItems.size)
        assertEquals(0, decoded.effectiveMetadata.recordCounts.medicationItems)
    }

    // 对应 iOS testMedicationItemImportRestoresDoseHistory。
    // iOS 用 ModelContext apply(.replace) 后 fetch 校验；Kotlin apply 为纯逻辑，
    // 改为断言 BackupApplyResult.medicationItemsToInsert 里恢复出的项与其 dose 历史（升序）。
    @Test
    fun testMedicationItemImportRestoresDoseHistory() {
        val item = MedicationItem(
            name = "舍曲林",
            currentDose = "1片",
            doseChanges = listOf(
                DoseChange(dose = "2片", changedAt = Instant.ofEpochSecond(1_700_000_000)),
                DoseChange(dose = "1片", changedAt = Instant.ofEpochSecond(1_700_086_400))
            )
        )
        val backup = BackupExportService.makeBackup(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            medicationItems = listOf(item),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )
        val decoded = BackupImportService.decodeBackup(BackupExportService.encode(backup))

        val result = BackupImportService.apply(
            backup = decoded,
            mode = BackupImportMode.REPLACE,
            existingCheckIns = emptyList(),
            existingEpisodes = emptyList(),
            existingMedications = emptyList(),
            existingFrictions = emptyList(),
            existingMedicationItems = emptyList(),
            allowAppLock = false
        )

        val restored = result.medicationItemsToInsert
        assertEquals(1, restored.size)
        assertEquals("1片", restored.first().currentDose)
        assertEquals(listOf("2片", "1片"), restored.first().sortedDoseHistory.map { it.dose })
    }

    // 对应 iOS testInvalidJSONImportFailsWithoutCrash。非法 JSON → corruptFile，不崩溃。
    @Test
    fun testInvalidJSONImportFailsWithoutCrash() {
        val invalid = "{ invalid json"

        assertThrows(BackupImportError.CorruptFile::class.java) {
            BackupImportService.decodeBackup(invalid)
        }
    }

    // 对应 iOS testUnsupportedBackupVersionReturnsClearError。
    // 备份版本高于当前 → unsupportedVersion(version)，且携带原始版本号。
    @Test
    fun testUnsupportedBackupVersionReturnsClearError() {
        val futureVersion = CareCockpitBackupDTO.CURRENT_VERSION + 1
        val backup = CareCockpitBackupDTO(
            backupVersion = futureVersion,
            dailyCheckIns = listOf(BackupMappers.toDTO(DailyCheckIn())),
            anxietyEpisodes = emptyList(),
            medicationLogs = emptyList(),
            studyFrictionLogs = emptyList(),
            appSettings = null
        )

        val error = assertThrows(BackupImportError.UnsupportedVersion::class.java) {
            BackupImportService.validate(backup)
        }
        assertEquals(futureVersion, error.version)
    }

    // 对应 iOS testInvalidAppNameReturnsClearError。appName 非 Care Cockpit → invalidAppName。
    @Test
    fun testInvalidAppNameReturnsClearError() {
        val backup = CareCockpitBackupDTO(
            appName = "Other App",
            dailyCheckIns = listOf(BackupMappers.toDTO(DailyCheckIn())),
            anxietyEpisodes = emptyList(),
            medicationLogs = emptyList(),
            studyFrictionLogs = emptyList(),
            appSettings = null
        )

        assertThrows(BackupImportError.InvalidAppName::class.java) {
            BackupImportService.validate(backup)
        }
    }

    // 对应 iOS testDuplicateRecordIDsReturnClearError。同一 id 出现两次 → duplicateRecordIDs。
    @Test
    fun testDuplicateRecordIDsReturnClearError() {
        val id = UUID.randomUUID()
        val first = DailyCheckIn(id = id)
        val second = DailyCheckIn(id = id, anxietyScore = 8)
        val backup = CareCockpitBackupDTO(
            dailyCheckIns = listOf(BackupMappers.toDTO(first), BackupMappers.toDTO(second)),
            anxietyEpisodes = emptyList(),
            medicationLogs = emptyList(),
            studyFrictionLogs = emptyList(),
            appSettings = null
        )

        assertThrows(BackupImportError.DuplicateRecordIDs::class.java) {
            BackupImportService.validate(backup)
        }
    }

    // 对应 iOS testPreflightReportsCountsSettingsSampleDataAndDuplicates。
    // preflight 统计记录数、是否含设置、是否含示例数据，并按 id+内容 key 计算潜在重复。
    @Test
    fun testPreflightReportsCountsSettingsSampleDataAndDuplicates() {
        val existing = DailyCheckIn(
            date = Instant.ofEpochSecond(1_700_000_000),
            note = "${SampleDataService.MARKER} 示例"
        )
        val backup = BackupExportService.makeBackup(
            checkIns = listOf(existing),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            sleepSessions = listOf(
                SleepSession(
                    startTime = existing.date,
                    endTime = existing.date.plusSeconds(3_600),
                    note = "${SampleDataService.MARKER} 示例"
                )
            ),
            settings = AppSettings(hasAcceptedDisclaimer = true),
            appBuildVersion = "test",
            deviceName = null
        )

        val preflight = BackupImportService.preflight(backup, existingCheckIns = listOf(existing))

        assertEquals(1, preflight.recordCounts.dailyCheckIns)
        assertEquals(1, preflight.recordCounts.sleepSessions)
        assertTrue(preflight.hasSettings)
        assertTrue(preflight.hasSampleData)
        assertEquals(1, preflight.duplicateDailyCheckIns)
        assertEquals(1, preflight.totalPotentialDuplicates)
    }

    // 对应 iOS testMergeImportDeduplicatesByStableID。
    // iOS 落库后 fetch 得 1 条；Kotlin apply 为纯逻辑：merge 模式按稳定 id 去重，
    // 备份里那条与现有 id 相同 → 不重复写入，checkInsToInsert 为空（最终仍只有现有 1 条）。
    @Test
    fun testMergeImportDeduplicatesByStableID() {
        val existing = DailyCheckIn(id = UUID.randomUUID(), anxietyScore = 6)

        val backup = BackupExportService.makeBackup(
            checkIns = listOf(existing),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )

        val result = BackupImportService.apply(
            backup = backup,
            mode = BackupImportMode.MERGE,
            existingCheckIns = listOf(existing),
            existingEpisodes = emptyList(),
            existingMedications = emptyList(),
            existingFrictions = emptyList(),
            allowAppLock = false
        )

        assertEquals(0, result.checkInsToInsert.size)
    }

    // 对应 iOS testReplaceImportValidationFailureDoesNotDeleteExistingData。
    // iOS 用 replace + 非法备份，apply 抛错且现有数据不被删除。
    // Kotlin apply 先 validate 再产出结果，校验失败时直接抛错、不返回任何 BackupApplyResult，
    // 调用方（Repository）因此不会执行清空/写入 → 现有数据天然不受影响。这里断言 apply 抛 invalidAppName。
    @Test
    fun testReplaceImportValidationFailureDoesNotDeleteExistingData() {
        val existing = DailyCheckIn(anxietyScore = 6)
        val invalidBackup = CareCockpitBackupDTO(
            appName = "Other App",
            dailyCheckIns = listOf(BackupMappers.toDTO(DailyCheckIn(anxietyScore = 8))),
            anxietyEpisodes = emptyList(),
            medicationLogs = emptyList(),
            studyFrictionLogs = emptyList(),
            appSettings = null
        )

        assertThrows(BackupImportError.InvalidAppName::class.java) {
            BackupImportService.apply(
                backup = invalidBackup,
                mode = BackupImportMode.REPLACE,
                existingCheckIns = listOf(existing),
                existingEpisodes = emptyList(),
                existingMedications = emptyList(),
                existingFrictions = emptyList(),
                allowAppLock = false
            )
        }
    }
}
