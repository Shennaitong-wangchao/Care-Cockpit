package com.shennaitong.carecockpit.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.shennaitong.carecockpit.data.local.CareCockpitDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// DataStore 单例（对应 iOS UserDefaults.standard）。
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "care_cockpit_prefs")

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CareCockpitDatabase =
        Room.databaseBuilder(context, CareCockpitDatabase::class.java, CareCockpitDatabase.DATABASE_NAME)
            // schema v1 → v2 → v3 真实迁移（Wave 0 §3 + Wave 3），保留用户数据。
            .addMigrations(CareCockpitDatabase.MIGRATION_1_2, CareCockpitDatabase.MIGRATION_2_3)
            // 仅作最后兜底：迁移缺口时不崩，重建库（配合 EntitlementStore 的迁移恢复提示）。
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideCheckInDao(db: CareCockpitDatabase): DailyCheckInDao = db.dailyCheckInDao()
    @Provides fun provideEpisodeDao(db: CareCockpitDatabase): AnxietyEpisodeDao = db.anxietyEpisodeDao()
    @Provides fun provideMedicationDao(db: CareCockpitDatabase): MedicationLogDao = db.medicationLogDao()
    @Provides fun provideFrictionDao(db: CareCockpitDatabase): StudyFrictionLogDao = db.studyFrictionLogDao()
    @Provides fun provideSleepDao(db: CareCockpitDatabase): SleepSessionDao = db.sleepSessionDao()
    @Provides fun provideSettingsDao(db: CareCockpitDatabase): AppSettingsDao = db.appSettingsDao()
    @Provides fun provideMedicationItemDao(db: CareCockpitDatabase): MedicationItemDao = db.medicationItemDao()
    // Wave 3 新模型 DAO。
    @Provides fun provideSafetyCardDao(db: CareCockpitDatabase): SafetyCardDao = db.safetyCardDao()
    @Provides fun provideEmergencyInfoCardDao(db: CareCockpitDatabase): EmergencyInfoCardDao = db.emergencyInfoCardDao()
    @Provides fun provideExportProfileDao(db: CareCockpitDatabase): ExportProfileDao = db.exportProfileDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> = context.dataStore

    // 系统时钟（B 桶洞察按 today 计算；注入便于测试替换为固定时钟，保证确定性 R9）。
    @Provides
    @Singleton
    fun provideClock(): java.time.Clock = java.time.Clock.systemDefaultZone()
}
