package com.shennaitong.carecockpit

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.shennaitong.carecockpit.data.local.CareCockpitDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Wave 3 Room 迁移 MIGRATION_2_3 的 SQL 单测，对齐 Migration1To2Test 的范式。
// 用 FrameworkSQLiteOpenHelper 建一个 v2 旧库（无 v6 三张新表）→ 直接调用 MIGRATION_2_3.migrate(db) →
// 用 PRAGMA table_info 验证三张新表及其列存在，并验证迁移后可写入/读回带新列的新行。
// Robolectric 提供本地 SQLite。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration2To3Test {

    // 建一个 version=2 的内存库。onCreate 里只铺一张已有表（app_settings 的 v2 形态），
    // 用于模拟「升级前库里已有旧表、但还没有 v6 三张新表」的状态。
    private fun openV2Database(): SupportSQLiteDatabase {
        val callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                // v2 app_settings（已含 Wave 0 的 healthDataConsent/featureFlags），代表升级前已存在的旧表。
                db.execSQL(
                    """
                    CREATE TABLE app_settings (
                        id TEXT NOT NULL PRIMARY KEY,
                        emergencyContactName TEXT,
                        emergencyContactPhone TEXT,
                        doctorNote TEXT,
                        hasAcceptedDisclaimer INTEGER NOT NULL,
                        isAppLockEnabled INTEGER,
                        healthDataConsent TEXT NOT NULL DEFAULT '{}',
                        featureFlags TEXT NOT NULL DEFAULT '[]',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                // 不会触发：本测试用 version=2 打开，再手动调用 migrate。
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

    // 表是否存在（sqlite_master 查询）。
    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean {
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)).use { c ->
            return c.moveToFirst()
        }
    }

    // 迁移前三张新表都不存在。
    @Test
    fun testNewTablesAbsentBeforeMigration() {
        val db = openV2Database()
        assertFalse(tableExists(db, "safety_cards"))
        assertFalse(tableExists(db, "emergency_info_cards"))
        assertFalse(tableExists(db, "export_profiles"))
        db.close()
    }

    // 迁移后三张新表都被建出，且列结构符合契约。
    @Test
    fun testMigrationCreatesAllNewTablesWithColumns() {
        val db = openV2Database()
        CareCockpitDatabase.MIGRATION_2_3.migrate(db)

        assertTrue(tableExists(db, "safety_cards"))
        assertTrue(tableExists(db, "emergency_info_cards"))
        assertTrue(tableExists(db, "export_profiles"))

        assertTrue(
            columnNames(db, "safety_cards").containsAll(
                listOf("id", "title", "content", "triggerTags", "sortOrder", "createdAt", "updatedAt")
            )
        )
        assertTrue(
            columnNames(db, "emergency_info_cards").containsAll(
                listOf(
                    "id", "medicalHistory", "allergies", "currentMedications",
                    "emergencyContactName", "emergencyContactPhone", "updatedAt"
                )
            )
        )
        assertTrue(
            columnNames(db, "export_profiles").containsAll(
                listOf("id", "audience", "redactionLevel", "includedDataTypes", "createdAt")
            )
        )

        db.close()
    }

    // 迁移后可正常写入并读回带新列的新行（验证列类型/约束可用）。
    @Test
    fun testCanInsertRowsAfterMigration() {
        val db = openV2Database()
        CareCockpitDatabase.MIGRATION_2_3.migrate(db)

        db.execSQL(
            "INSERT INTO safety_cards (id, title, content, triggerTags, sortOrder, createdAt, updatedAt) " +
                "VALUES ('SC1', '睡不着时', '做 4-7-8 呼吸', '[\"失眠\"]', 1, 1000, 2000)"
        )
        db.query("SELECT title, triggerTags, sortOrder FROM safety_cards WHERE id = 'SC1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("睡不着时", c.getString(0))
            assertEquals("[\"失眠\"]", c.getString(1))
            assertEquals(1, c.getInt(2))
        }

        db.execSQL(
            "INSERT INTO emergency_info_cards (id, medicalHistory, allergies, currentMedications, " +
                "emergencyContactName, emergencyContactPhone, updatedAt) " +
                "VALUES ('EC1', '随访中', '青霉素', '按医嘱', '家人', '13800000000', 3000)"
        )
        db.query("SELECT allergies, emergencyContactPhone FROM emergency_info_cards WHERE id = 'EC1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("青霉素", c.getString(0))
            assertEquals("13800000000", c.getString(1))
        }

        db.execSQL(
            "INSERT INTO export_profiles (id, audience, redactionLevel, includedDataTypes, createdAt) " +
                "VALUES ('EP1', 'doctor', 'strict', '[\"sleep\"]', 4000)"
        )
        db.query("SELECT audience, redactionLevel, includedDataTypes FROM export_profiles WHERE id = 'EP1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("doctor", c.getString(0))
            assertEquals("strict", c.getString(1))
            assertEquals("[\"sleep\"]", c.getString(2))
        }

        db.close()
    }

    // 迁移不影响既有旧表（app_settings 仍在、数据不丢）。
    @Test
    fun testMigrationKeepsExistingTable() {
        val db = openV2Database()
        db.execSQL(
            "INSERT INTO app_settings (id, emergencyContactName, emergencyContactPhone, doctorNote, " +
                "hasAcceptedDisclaimer, isAppLockEnabled, healthDataConsent, featureFlags, createdAt, updatedAt) " +
                "VALUES ('AS1', NULL, NULL, NULL, 1, 0, '{}', '[]', 1000, 1000)"
        )
        CareCockpitDatabase.MIGRATION_2_3.migrate(db)

        assertTrue(tableExists(db, "app_settings"))
        db.query("SELECT hasAcceptedDisclaimer FROM app_settings WHERE id = 'AS1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.close()
    }
}
