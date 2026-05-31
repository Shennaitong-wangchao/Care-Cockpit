package com.shennaitong.carecockpit.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shennaitong.carecockpit.data.local.dao.AnxietyEpisodeDao
import com.shennaitong.carecockpit.data.local.dao.AppSettingsDao
import com.shennaitong.carecockpit.data.local.dao.DailyCheckInDao
import com.shennaitong.carecockpit.data.local.dao.MedicationItemDao
import com.shennaitong.carecockpit.data.local.dao.MedicationLogDao
import com.shennaitong.carecockpit.data.local.dao.SleepSessionDao
import com.shennaitong.carecockpit.data.local.dao.StudyFrictionLogDao
import com.shennaitong.carecockpit.data.local.entity.AnxietyEpisodeEntity
import com.shennaitong.carecockpit.data.local.entity.AppSettingsEntity
import com.shennaitong.carecockpit.data.local.entity.DailyCheckInEntity
import com.shennaitong.carecockpit.data.local.entity.DoseChangeEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationLogEntity
import com.shennaitong.carecockpit.data.local.entity.SleepSessionEntity
import com.shennaitong.carecockpit.data.local.entity.StudyFrictionLogEntity

// 对应 iOS ModelContainerFactory.schema 的 8 个 @Model。
@Database(
    entities = [
        DailyCheckInEntity::class,
        AnxietyEpisodeEntity::class,
        MedicationLogEntity::class,
        MedicationItemEntity::class,
        DoseChangeEntity::class,
        StudyFrictionLogEntity::class,
        SleepSessionEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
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
    }
}
