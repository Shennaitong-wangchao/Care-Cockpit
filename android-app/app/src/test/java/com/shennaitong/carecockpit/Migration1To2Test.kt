package com.shennaitong.carecockpit

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.shennaitong.carecockpit.data.local.CareCockpitDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Wave 0 §3 Room 迁移 MIGRATION_1_2 的 SQL 单测。
// 不依赖 androidx.room:room-testing（未引入），改为：用 FrameworkSQLiteOpenHelper 建一个 v1 旧库 +
// 插入旧行 → 直接调用 MIGRATION_1_2.migrate(db) → 用 PRAGMA table_info 验证新列存在、
// 并验证旧行在新列上拿到契约默认值（source='manual'、tags/featureFlags='[]'、consent='{}'、
// externalId/importedAt=null）。Robolectric 提供本地 SQLite。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration1To2Test {

    // 建一个 version=1 的内存库，onCreate 里铺 v1 旧 schema（仅迁移涉及的表）。
    private fun openV1Database(): SupportSQLiteDatabase {
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                // v1 sleep_sessions：无 source/externalId/importedAt。
                db.execSQL(
                    """
                    CREATE TABLE sleep_sessions (
                        id TEXT NOT NULL PRIMARY KEY,
                        startTime INTEGER NOT NULL,
                        endTime INTEGER,
                        durationMinutes INTEGER,
                        sleepType TEXT NOT NULL,
                        sleepQuality INTEGER NOT NULL,
                        wakeEnergy INTEGER NOT NULL,
                        wakeMood INTEGER NOT NULL,
                        preSleepState TEXT NOT NULL,
                        afterWakeState TEXT NOT NULL,
                        relatedMedication INTEGER NOT NULL,
                        relatedAnxiety INTEGER NOT NULL,
                        relatedIllness INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        isSampleData INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER
                    )
                    """.trimIndent()
                )
                // v1 daily_check_ins：无 tags。
                db.execSQL(
                    """
                    CREATE TABLE daily_check_ins (
                        id TEXT NOT NULL PRIMARY KEY,
                        date INTEGER NOT NULL,
                        moodScore INTEGER NOT NULL,
                        anxietyScore INTEGER NOT NULL,
                        energyScore INTEGER NOT NULL,
                        sleepHours REAL NOT NULL,
                        sleepQuality INTEGER NOT NULL,
                        bodyStatus TEXT,
                        startupDifficulty INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // v1 anxiety_episodes：无 tags。
                db.execSQL(
                    """
                    CREATE TABLE anxiety_episodes (
                        id TEXT NOT NULL PRIMARY KEY,
                        startTime INTEGER NOT NULL,
                        endTime INTEGER,
                        intensity INTEGER NOT NULL,
                        symptoms TEXT NOT NULL,
                        triggers TEXT NOT NULL,
                        copingActions TEXT NOT NULL,
                        medicationTaken INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER
                    )
                    """.trimIndent()
                )
                // v1 medication_logs：无 tags。
                db.execSQL(
                    """
                    CREATE TABLE medication_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        time INTEGER NOT NULL,
                        medicineName TEXT NOT NULL,
                        doseText TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        effectOnsetMinutes INTEGER,
                        sedationLevel INTEGER NOT NULL,
                        sedationDurationHours REAL,
                        sideEffects TEXT NOT NULL,
                        note TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER
                    )
                    """.trimIndent()
                )
                // v1 app_settings：无 healthDataConsent/featureFlags。
                db.execSQL(
                    """
                    CREATE TABLE app_settings (
                        id TEXT NOT NULL PRIMARY KEY,
                        emergencyContactName TEXT,
                        emergencyContactPhone TEXT,
                        doctorNote TEXT,
                        hasAcceptedDisclaimer INTEGER NOT NULL,
                        isAppLockEnabled INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // 各表插入一行旧数据，用于验证迁移后旧行在新列上取默认值。
                db.execSQL(
                    "INSERT INTO sleep_sessions (id, startTime, endTime, durationMinutes, sleepType, " +
                        "sleepQuality, wakeEnergy, wakeMood, preSleepState, afterWakeState, " +
                        "relatedMedication, relatedAnxiety, relatedIllness, note, isSampleData, createdAt, updatedAt) " +
                        "VALUES ('S1', 1000, 2000, 60, '夜间睡眠', 5, 5, 5, '[]', '[]', 0, 0, 0, '旧睡眠', NULL, 1000, 2000)"
                )
                db.execSQL(
                    "INSERT INTO daily_check_ins (id, date, moodScore, anxietyScore, energyScore, sleepHours, " +
                        "sleepQuality, bodyStatus, startupDifficulty, note, createdAt, updatedAt) " +
                        "VALUES ('C1', 1000, 5, 5, 5, 7.0, 5, NULL, 5, '旧打卡', 1000, 1000)"
                )
                db.execSQL(
                    "INSERT INTO anxiety_episodes (id, startTime, endTime, intensity, symptoms, triggers, " +
                        "copingActions, medicationTaken, note, createdAt, updatedAt) " +
                        "VALUES ('A1', 1000, NULL, 5, '[]', '[]', '[]', 0, '旧发作', 1000, NULL)"
                )
                db.execSQL(
                    "INSERT INTO medication_logs (id, time, medicineName, doseText, reason, effectOnsetMinutes, " +
                        "sedationLevel, sedationDurationHours, sideEffects, note, createdAt, updatedAt) " +
                        "VALUES ('M1', 1000, '按医嘱药物', '1片', '睡前', NULL, 0, NULL, '[]', '旧用药', 1000, NULL)"
                )
                db.execSQL(
                    "INSERT INTO app_settings (id, emergencyContactName, emergencyContactPhone, doctorNote, " +
                        "hasAcceptedDisclaimer, isAppLockEnabled, createdAt, updatedAt) " +
                        "VALUES ('AS1', NULL, NULL, NULL, 1, 0, 1000, 1000)"
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                // 不会触发：本测试用 version=1 打开，再手动调用 migrate。
            }
        }
        val config = SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
            .name(null) // name=null → 内存库，测试隔离。
            .callback(callback)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        return helper.writableDatabase
    }

    // 读取某表的列名集合。
    private fun columnNames(db: SupportSQLiteDatabase, table: String): Set<String> {
        val names = mutableSetOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                names.add(cursor.getString(nameIdx))
            }
        }
        return names
    }

    // 新列存在性：迁移后五张表都长出契约要求的列。
    @Test
    fun testMigrationAddsAllNewColumns() {
        val db = openV1Database()
        CareCockpitDatabase.MIGRATION_1_2.migrate(db)

        val sleepCols = columnNames(db, "sleep_sessions")
        assertTrue(sleepCols.containsAll(listOf("source", "externalId", "importedAt")))

        assertTrue(columnNames(db, "daily_check_ins").contains("tags"))
        assertTrue(columnNames(db, "anxiety_episodes").contains("tags"))
        assertTrue(columnNames(db, "medication_logs").contains("tags"))

        val settingsCols = columnNames(db, "app_settings")
        assertTrue(settingsCols.containsAll(listOf("healthDataConsent", "featureFlags")))

        db.close()
    }

    // 旧行默认值：迁移后旧数据在新列上取契约默认（不为脏值，向后兼容）。
    @Test
    fun testMigrationBackfillsDefaultsForExistingRows() {
        val db = openV1Database()
        CareCockpitDatabase.MIGRATION_1_2.migrate(db)

        db.query("SELECT source, externalId, importedAt FROM sleep_sessions WHERE id = 'S1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("manual", c.getString(0))
            assertTrue(c.isNull(1)) // externalId
            assertTrue(c.isNull(2)) // importedAt
        }

        db.query("SELECT tags FROM daily_check_ins WHERE id = 'C1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("[]", c.getString(0))
        }
        db.query("SELECT tags FROM anxiety_episodes WHERE id = 'A1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("[]", c.getString(0))
        }
        db.query("SELECT tags FROM medication_logs WHERE id = 'M1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("[]", c.getString(0))
        }

        db.query("SELECT healthDataConsent, featureFlags FROM app_settings WHERE id = 'AS1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("{}", c.getString(0))
            assertEquals("[]", c.getString(1))
        }

        db.close()
    }

    // 迁移幂等性边界：迁移后可正常写入带新列的新行（验证列类型/约束可用）。
    @Test
    fun testCanInsertRowsWithNewColumnsAfterMigration() {
        val db = openV1Database()
        CareCockpitDatabase.MIGRATION_1_2.migrate(db)

        db.execSQL(
            "INSERT INTO sleep_sessions (id, startTime, endTime, durationMinutes, sleepType, " +
                "sleepQuality, wakeEnergy, wakeMood, preSleepState, afterWakeState, " +
                "relatedMedication, relatedAnxiety, relatedIllness, note, isSampleData, " +
                "source, externalId, importedAt, createdAt, updatedAt) " +
                "VALUES ('S2', 3000, 4000, 60, '夜间睡眠', 6, 6, 6, '[]', '[]', 0, 0, 0, '导入睡眠', NULL, " +
                "'healthImport', 'hc-1', 5000, 3000, 4000)"
        )

        db.query("SELECT source, externalId, importedAt FROM sleep_sessions WHERE id = 'S2'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("healthImport", c.getString(0))
            assertEquals("hc-1", c.getString(1))
            assertEquals(5000L, c.getLong(2))
        }

        db.close()
    }
}
