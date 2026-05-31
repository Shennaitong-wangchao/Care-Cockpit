package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.data.backup.BackupExportService
import com.shennaitong.carecockpit.data.backup.BackupImportMode
import com.shennaitong.carecockpit.data.backup.BackupImportService
import com.shennaitong.carecockpit.data.backup.BackupMappers
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.ExportAudience
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.RedactionLevel
import com.shennaitong.carecockpit.domain.model.SafetyCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

// Wave 3 备份 v6 兼容契约（R10 生死线）单测，对齐 iOS BackupV6CompatibilityTests。覆盖：
//  ① v5 旧 JSON（无 v6 新模型）解码 → safetyCards/emergencyInfoCards/exportProfiles 取空（向后兼容）。
//  ② v6 含全部新模型 round-trip 无损（SafetyCard/EmergencyInfoCard/ExportProfile，含枚举小写字符串）。
//  ③ 枚举未知值/缺失各自回退（audience→myself、redactionLevel→standard）。
//  ④ merge 按 id 跳过已存在新模型。
class BackupV6CompatibilityTest {

    // ① v5 旧备份（仅 v5 字段，无 v6 新模型数组）能解码，新模型数组缺失即取空。
    @Test
    fun testLegacyV5BackupDecodesWithEmptyNewModelArrays() {
        val json = """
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
                "sleepHours": 7.0,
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
        """.trimIndent()

        val decoded = BackupImportService.decodeBackup(json)

        // v5 旧字段仍正确解码。
        assertEquals(5, decoded.backupVersion)
        assertEquals(listOf("考试周"), decoded.dailyCheckIns.first().tags)

        // v6 新模型数组缺失即取空。
        assertTrue(decoded.safetyCards.isEmpty())
        assertTrue(decoded.emergencyInfoCards.isEmpty())
        assertTrue(decoded.exportProfiles.isEmpty())
    }

    // ② v6 含全部新模型 round-trip 后逐字段无损。
    @Test
    fun testV6RoundTripPreservesNewModels() {
        val safetyCard = SafetyCard(
            title = "睡不着时",
            content = "起来喝口温水，做 4-7-8 呼吸，需要时联系家人。",
            triggerTags = listOf("失眠", "夜间"),
            sortOrder = 2
        )
        val emergencyCard = EmergencyInfoCard(
            medicalHistory = "焦虑障碍随访中",
            allergies = "青霉素",
            currentMedications = "按医嘱药物 1 片/晚",
            emergencyContactName = "家人",
            emergencyContactPhone = "13800000000"
        )
        val exportProfile = ExportProfile(
            audience = ExportAudience.DOCTOR,
            redactionLevel = RedactionLevel.STRICT,
            includedDataTypes = listOf("anxiety", "sleep", "medication")
        )

        val backup = BackupExportService.makeBackup(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            safetyCards = listOf(safetyCard),
            emergencyInfoCards = listOf(emergencyCard),
            exportProfiles = listOf(exportProfile),
            appBuildVersion = "test",
            deviceName = null
        )

        val decoded = BackupImportService.decodeBackup(BackupExportService.encode(backup))

        // 版本号已抬到 6 / schema 抬到 5。
        assertEquals(6, decoded.backupVersion)
        assertEquals(5, decoded.effectiveMetadata.schemaVersion)

        // SafetyCard 无损。
        val card = decoded.safetyCards.first()
        assertEquals("睡不着时", card.title)
        assertEquals(listOf("失眠", "夜间"), card.triggerTags)
        assertEquals(2, card.sortOrder)

        // EmergencyInfoCard 无损。
        val emergency = decoded.emergencyInfoCards.first()
        assertEquals("青霉素", emergency.allergies)
        assertEquals("13800000000", emergency.emergencyContactPhone)

        // ExportProfile 无损（枚举走小写字符串）。
        val profile = decoded.exportProfiles.first()
        assertEquals("doctor", profile.audience)
        assertEquals("strict", profile.redactionLevel)
        assertEquals(listOf("anxiety", "sleep", "medication"), profile.includedDataTypes)

        // 经 toModel 回到 domain 枚举。
        val profileModel = BackupMappers.toModel(profile)
        assertEquals(ExportAudience.DOCTOR, profileModel.audience)
        assertEquals(RedactionLevel.STRICT, profileModel.redactionLevel)
    }

    // ② 枚举在备份 JSON 里编码为小写字符串。
    @Test
    fun testExportProfileEnumsEncodeAsLowercaseString() {
        val profile = ExportProfile(audience = ExportAudience.FAMILY, redactionLevel = RedactionLevel.MINIMAL)
        val dto = BackupMappers.toDTO(profile)
        val text = BackupExportService.json.encodeToString(
            com.shennaitong.carecockpit.data.backup.ExportProfileBackupDTO.serializer(), dto
        )
        assertTrue(text.contains("\"family\""))
        assertTrue(text.contains("\"minimal\""))
    }

    // ③ 枚举未知值/缺失各自回退。
    @Test
    fun testExportEnumsDecodeFallBackForUnknownValue() {
        assertEquals(ExportAudience.DOCTOR, ExportAudience.decode("doctor"))
        assertEquals(ExportAudience.MYSELF, ExportAudience.decode("bogus"))
        assertEquals(ExportAudience.MYSELF, ExportAudience.decode(null))
        assertEquals(RedactionLevel.STRICT, RedactionLevel.decode("strict"))
        assertEquals(RedactionLevel.STANDARD, RedactionLevel.decode("bogus"))
        assertEquals(RedactionLevel.STANDARD, RedactionLevel.decode(null))
    }

    // ③ DTO 里 audience 为未知字符串时，toModel 回退 myself（脏数据不崩）。
    @Test
    fun testUnknownAudienceFallsBackToMyself() {
        val dto = BackupMappers.toDTO(ExportProfile()).copy(audience = "someFutureAudience")
        assertEquals(ExportAudience.MYSELF, BackupMappers.toModel(dto).audience)
    }

    // ④ merge 模式按 id 跳过已存在新模型，只插入新卡片。
    @Test
    fun testV6MergeSkipsExistingById() {
        val existing = SafetyCard(title = "已有卡", content = "原内容", sortOrder = 0)
        val sameIdCard = SafetyCard(id = existing.id, title = "备份同 ID 卡", content = "备份内容")
        val newCard = SafetyCard(title = "新卡", content = "新内容")

        val backup = BackupExportService.makeBackup(
            checkIns = listOf(DailyCheckIn()),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            safetyCards = listOf(sameIdCard, newCard),
            appBuildVersion = "test",
            deviceName = null
        )
        val decoded = BackupImportService.decodeBackup(BackupExportService.encode(backup))

        val result = BackupImportService.apply(
            backup = decoded,
            mode = BackupImportMode.MERGE,
            existingCheckIns = emptyList(),
            existingEpisodes = emptyList(),
            existingMedications = emptyList(),
            existingFrictions = emptyList(),
            existingSafetyCards = listOf(existing),
            allowAppLock = false
        )

        // 同 ID 卡被跳过，只新增 newCard。
        assertEquals(1, result.safetyCardsToInsert.size)
        assertEquals("新卡", result.safetyCardsToInsert.first().title)
    }

    // ④ replace 模式全量写入（现有项由 Repo 先清空），不按 id 跳过。
    @Test
    fun testV6ReplaceInsertsAll() {
        val card = SafetyCard(id = UUID.randomUUID(), title = "卡片")
        val emergency = EmergencyInfoCard(medicalHistory = "随访中")
        val profile = ExportProfile(audience = ExportAudience.FAMILY, includedDataTypes = listOf("sleep"))

        val backup = BackupExportService.makeBackup(
            checkIns = listOf(DailyCheckIn()),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            safetyCards = listOf(card),
            emergencyInfoCards = listOf(emergency),
            exportProfiles = listOf(profile),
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
            // replace 模式即便传入现有同 id 卡片，也应全量写入。
            existingSafetyCards = listOf(SafetyCard(id = card.id, title = "旧卡")),
            allowAppLock = false
        )

        assertEquals(1, result.safetyCardsToInsert.size)
        assertEquals(1, result.emergencyInfoCardsToInsert.size)
        assertEquals(1, result.exportProfilesToInsert.size)
        assertEquals("随访中", result.emergencyInfoCardsToInsert.first().medicalHistory)
        assertEquals(listOf("sleep"), result.exportProfilesToInsert.first().includedDataTypes)
    }
}
