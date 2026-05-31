package com.shennaitong.carecockpit.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shennaitong.carecockpit.data.local.dao.AnxietyEpisodeDao
import com.shennaitong.carecockpit.data.local.dao.AppSettingsDao
import com.shennaitong.carecockpit.data.local.dao.DailyCheckInDao
import com.shennaitong.carecockpit.data.local.dao.EmergencyInfoCardDao
import com.shennaitong.carecockpit.data.local.dao.ExportProfileDao
import com.shennaitong.carecockpit.data.local.dao.MedicationItemDao
import com.shennaitong.carecockpit.data.local.dao.MedicationLogDao
import com.shennaitong.carecockpit.data.local.dao.SafetyCardDao
import com.shennaitong.carecockpit.data.local.dao.SleepSessionDao
import com.shennaitong.carecockpit.data.local.dao.StudyFrictionLogDao
import com.shennaitong.carecockpit.data.local.entity.AnxietyEpisodeEntity
import com.shennaitong.carecockpit.data.local.entity.AppSettingsEntity
import com.shennaitong.carecockpit.data.local.entity.DailyCheckInEntity
import com.shennaitong.carecockpit.data.local.entity.DoseChangeEntity
import com.shennaitong.carecockpit.data.local.entity.EmergencyInfoCardEntity
import com.shennaitong.carecockpit.data.local.entity.ExportProfileEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationLogEntity
import com.shennaitong.carecockpit.data.local.entity.SafetyCardEntity
import com.shennaitong.carecockpit.data.local.entity.SleepSessionEntity
import com.shennaitong.carecockpit.data.local.entity.StudyFrictionLogEntity

// 对应 iOS ModelContainerFactory.schema 的 11 个 @Model（Wave 3 新增 SafetyCard/EmergencyInfoCard/ExportProfile）。
@Database(
    entities = [
        DailyCheckInEntity::class,
        AnxietyEpisodeEntity::class,
        MedicationLogEntity::class,
        MedicationItemEntity::class,
        DoseChangeEntity::class,
        StudyFrictionLogEntity::class,
        SleepSessionEntity::class,
        AppSettingsEntity::class,
        // Wave 3 新模型：必须加进 @Database，否则 dao()/insert 会崩。
        SafetyCardEntity::class,
        EmergencyInfoCardEntity::class,
        ExportProfileEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class CareCockpitDatabase : RoomDatabase() {
    abstract fun dailyCheckInDao(): DailyCheckInDao
    abstract fun anxietyEpisodeDao(): AnxietyEpisodeDao
    abstract fun medicationLogDao(): MedicationLogDao
    abstract fun studyFrictionLogDao(): StudyFrictionLogDao
    abstract fun sleepSessionDao(): SleepSessionDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun medicationItemDao(): MedicationItemDao
    // Wave 3 新模型 DAO。
    abstract fun safetyCardDao(): SafetyCardDao
    abstract fun emergencyInfoCardDao(): EmergencyInfoCardDao
    abstract fun exportProfileDao(): ExportProfileDao

    companion object {
        const val DATABASE_NAME = "care_cockpit.db"

        // Wave 0 §3：schema v1 → v2，对受影响表 ADD COLUMN，对齐契约新增字段。
        // 列类型须与 Room 为 v2 实体生成的期望 schema 一致，否则 Room 启动校验会失败：
        //  - List<String> 经 Converters.stringListToJson 返回非空 String → TEXT NOT NULL，默认 '[]'。
        //  - source 为非空 String → TEXT NOT NULL DEFAULT 'manual'。
        //  - externalId 为可空 String → TEXT（可空，无默认）。
        //  - importedAt 为可空 Instant（存毫秒）→ INTEGER（可空）。
        //  - healthDataConsent 为非空 String → TEXT NOT NULL DEFAULT '{}'。
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // sleep_sessions：A1 导入去重三件套。
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'")
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN externalId TEXT")
                db.execSQL("ALTER TABLE sleep_sessions ADD COLUMN importedAt INTEGER")

                // 三类记录的自由标签（服务 B6）。
                db.execSQL("ALTER TABLE daily_check_ins ADD COLUMN tags TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE anxiety_episodes ADD COLUMN tags TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE medication_logs ADD COLUMN tags TEXT NOT NULL DEFAULT '[]'")

                // app_settings：健康同意开关 + 灰度标识。
                db.execSQL("ALTER TABLE app_settings ADD COLUMN healthDataConsent TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN featureFlags TEXT NOT NULL DEFAULT '[]'")
            }
        }

        // Wave 3：schema v2 → v3，新建 3 张表（D5 SafetyCard / D6 EmergencyInfoCard / C4 ExportProfile）。
        // 列结构须与 Room 为 v3 实体生成的期望 schema 一致（名称/affinity/notNull/主键位置），否则启动校验失败：
        //  - id 为非空 UUID（存 String）→ TEXT NOT NULL PRIMARY KEY。
        //  - String 字段 → TEXT NOT NULL。
        //  - List<String>（经 Converters.stringListToJson 返回非空 String）→ TEXT NOT NULL。
        //  - Int → INTEGER NOT NULL；Instant（存毫秒）→ INTEGER，可空与否对齐字段声明。
        // 新表无既有行，NOT NULL 列无需 DEFAULT；Room 校验不比较未声明的 defaultValue。
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `safety_cards` (" +
                        "`id` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, " +
                        "`triggerTags` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `emergency_info_cards` (" +
                        "`id` TEXT NOT NULL, `medicalHistory` TEXT NOT NULL, `allergies` TEXT NOT NULL, " +
                        "`currentMedications` TEXT NOT NULL, `emergencyContactName` TEXT NOT NULL, " +
                        "`emergencyContactPhone` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `export_profiles` (" +
                        "`id` TEXT NOT NULL, `audience` TEXT NOT NULL, `redactionLevel` TEXT NOT NULL, " +
                        "`includedDataTypes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }
    }
}
