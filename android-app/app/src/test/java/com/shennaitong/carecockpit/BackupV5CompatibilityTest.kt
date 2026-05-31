package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.data.backup.BackupExportService
import com.shennaitong.carecockpit.data.backup.BackupImportService
import com.shennaitong.carecockpit.data.backup.BackupMappers
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.HealthDataConsent
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.SleepSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// Wave 0 §2 备份 v5 兼容契约（R10 生死线）的单测。覆盖三点：
//  ① 旧 v4 备份（无新字段）反序列化时新字段取默认值（向后兼容）。
//  ② v5 含新字段 round-trip 无损（source/externalId/importedAt/tags/healthDataConsent/featureFlags）。
//  ③ 新字段缺失时各 DTO 默认值与契约一致（source=manual、tags=[]、consent 全关、featureFlags=[]）。
// fixture 不在本 agent 范围内新增 v5 文件，v5 用例在代码内构造 DTO，保持自洽、不与 fixture owner 冲突。
class BackupV5CompatibilityTest {

    // 读取测试资源里的 v4 旧备份 fixture（无 source/externalId/importedAt/tags/healthDataConsent/featureFlags）。
    private fun readV4LegacyFixture(): String {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/backup_v4_legacy.json")
            ?: error("缺少 fixtures/backup_v4_legacy.json")
        return stream.bufferedReader().use { it.readText() }
    }

    // ① 旧 v4 备份能成功导入，且所有 v5 新字段在缺失时取默认值。
    @Test
    fun testV4LegacyBackupDecodesWithDefaultsForNewFields() {
        val decoded = BackupImportService.decodeBackup(readV4LegacyFixture())

        // 版本号是旧的 4，但 < 当前 5，应允许导入。
        assertEquals(4, decoded.effectiveMetadata.backupVersion)

        // tags 缺失 → 空列表。
        assertTrue(decoded.dailyCheckIns.all { it.tags.isEmpty() })
        assertTrue(decoded.anxietyEpisodes.all { it.tags.isEmpty() })
        assertTrue(decoded.medicationLogs.all { it.tags.isEmpty() })

        // SleepSession 新字段缺失 → source=manual、externalId/importedAt=null。
        val sleep = decoded.sleepSessions.first()
        assertEquals("manual", sleep.source)
        assertNull(sleep.externalId)
        assertNull(sleep.importedAt)

        // AppSettings 新字段缺失 → consent 全关、featureFlags 空。
        val settings = decoded.appSettings!!
        assertEquals(HealthDataConsent.allDisabled, settings.healthDataConsent)
        assertFalse(settings.healthDataConsent.sleep)
        assertTrue(settings.featureFlags.isEmpty())
    }

    // ① 经 toModel 映射回 domain 后，缺字段同样落到默认（覆盖映射层而非仅 DTO 层）。
    @Test
    fun testV4LegacyMapsToDomainWithDefaults() {
        val decoded = BackupImportService.decodeBackup(readV4LegacyFixture())

        val sleepModel = BackupMappers.toModel(decoded.sleepSessions.first())
        assertEquals(SleepSource.MANUAL, sleepModel.source)
        assertNull(sleepModel.externalId)
        assertNull(sleepModel.importedAt)

        val checkInModel = BackupMappers.toModel(decoded.dailyCheckIns.first())
        assertTrue(checkInModel.tags.isEmpty())
    }

    // ② v5 含全部新字段的备份 round-trip 后逐字段无损。
    @Test
    fun testV5RoundTripPreservesNewFields() {
        val importedAt = Instant.ofEpochSecond(1_700_100_000)
        val backup = BackupExportService.makeBackup(
            checkIns = listOf(DailyCheckIn(note = "带标签", tags = listOf("考试周", "失眠"))),
            episodes = listOf(AnxietyEpisode(intensity = 7, tags = listOf("夜间"))),
            medications = listOf(MedicationLog(medicineName = "按医嘱药物", tags = listOf("睡前"))),
            frictions = emptyList(),
            sleepSessions = listOf(
                SleepSession(
                    startTime = Instant.ofEpochSecond(1_700_000_000),
                    endTime = Instant.ofEpochSecond(1_700_021_600),
                    sleepType = "夜间睡眠",
                    source = SleepSource.HEALTH_IMPORT,
                    externalId = "hc-roundtrip-0001",
                    importedAt = importedAt
                )
            ),
            settings = AppSettings(
                hasAcceptedDisclaimer = true,
                healthDataConsent = HealthDataConsent(sleep = true, heartRate = false, hrv = true),
                featureFlags = listOf("insightEngine", "sleepImport")
            ),
            appBuildVersion = "test",
            deviceName = null
        )

        val decoded = BackupImportService.decodeBackup(BackupExportService.encode(backup))

        // 标签无损。
        assertEquals(listOf("考试周", "失眠"), decoded.dailyCheckIns.first().tags)
        assertEquals(listOf("夜间"), decoded.anxietyEpisodes.first().tags)
        assertEquals(listOf("睡前"), decoded.medicationLogs.first().tags)

        // 睡眠来源三件套无损。
        val sleep = decoded.sleepSessions.first()
        assertEquals("healthImport", sleep.source)
        assertEquals("hc-roundtrip-0001", sleep.externalId)
        assertEquals(importedAt, sleep.importedAt)
        // 经 toModel 回到 domain 枚举。
        assertEquals(SleepSource.HEALTH_IMPORT, BackupMappers.toModel(sleep).source)

        // 设置新字段无损。
        val settings = decoded.appSettings!!
        assertEquals(HealthDataConsent(sleep = true, heartRate = false, hrv = true), settings.healthDataConsent)
        assertEquals(listOf("insightEngine", "sleepImport"), settings.featureFlags)
    }

    // ② 导出端写入当前版本号（Wave 3 已抬升到 6 / schema 5）。
    @Test
    fun testExportedBackupUsesCurrentVersion() {
        val backup = BackupExportService.makeBackup(
            checkIns = listOf(DailyCheckIn()),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null,
            appBuildVersion = "test",
            deviceName = null
        )
        assertEquals(6, backup.backupVersion)
        assertEquals(5, backup.effectiveMetadata.schemaVersion)
    }

    // ③ 未知 source 字符串 round-trip 后 toModel 回退 manual（脏数据不崩）。
    @Test
    fun testUnknownSleepSourceFallsBackToManual() {
        val session = SleepSession(
            startTime = Instant.ofEpochSecond(1_700_000_000),
            endTime = Instant.ofEpochSecond(1_700_003_600)
        )
        val dto = BackupMappers.toDTO(session).copy(source = "someFutureSource")
        assertEquals(SleepSource.MANUAL, BackupMappers.toModel(dto).source)
    }
}
