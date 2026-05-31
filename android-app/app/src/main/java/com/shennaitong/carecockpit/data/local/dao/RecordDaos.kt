package com.shennaitong.carecockpit.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.shennaitong.carecockpit.data.local.entity.AnxietyEpisodeEntity
import com.shennaitong.carecockpit.data.local.entity.DailyCheckInEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationLogEntity
import com.shennaitong.carecockpit.data.local.entity.SleepSessionEntity
import com.shennaitong.carecockpit.data.local.entity.StudyFrictionLogEntity
import kotlinx.coroutines.flow.Flow

// 每个 DAO 对应 iOS 里 @Query 读取 + modelContext 增删改的能力。
// observeXxx 用 Flow 对应 SwiftUI @Query 的实时刷新；getXxx 一次性读取供导出/聚合用。

@Dao
interface DailyCheckInDao {
    @Query("SELECT * FROM daily_check_ins ORDER BY date DESC")
    fun observeAll(): Flow<List<DailyCheckInEntity>>

    @Query("SELECT * FROM daily_check_ins ORDER BY date DESC")
    suspend fun getAll(): List<DailyCheckInEntity>

    @Query("SELECT * FROM daily_check_ins WHERE id = :id")
    suspend fun getById(id: java.util.UUID): DailyCheckInEntity?

    @Upsert
    suspend fun upsert(entity: DailyCheckInEntity)

    @Delete
    suspend fun delete(entity: DailyCheckInEntity)

    @Query("DELETE FROM daily_check_ins")
    suspend fun deleteAll()
}

@Dao
interface AnxietyEpisodeDao {
    @Query("SELECT * FROM anxiety_episodes ORDER BY startTime DESC")
    fun observeAll(): Flow<List<AnxietyEpisodeEntity>>

    @Query("SELECT * FROM anxiety_episodes ORDER BY startTime DESC")
    suspend fun getAll(): List<AnxietyEpisodeEntity>

    @Query("SELECT * FROM anxiety_episodes WHERE id = :id")
    suspend fun getById(id: java.util.UUID): AnxietyEpisodeEntity?

    @Upsert
    suspend fun upsert(entity: AnxietyEpisodeEntity)

    @Delete
    suspend fun delete(entity: AnxietyEpisodeEntity)

    @Query("DELETE FROM anxiety_episodes")
    suspend fun deleteAll()
}

@Dao
interface MedicationLogDao {
    @Query("SELECT * FROM medication_logs ORDER BY time DESC")
    fun observeAll(): Flow<List<MedicationLogEntity>>

    @Query("SELECT * FROM medication_logs ORDER BY time DESC")
    suspend fun getAll(): List<MedicationLogEntity>

    @Query("SELECT * FROM medication_logs WHERE id = :id")
    suspend fun getById(id: java.util.UUID): MedicationLogEntity?

    @Upsert
    suspend fun upsert(entity: MedicationLogEntity)

    @Delete
    suspend fun delete(entity: MedicationLogEntity)

    @Query("DELETE FROM medication_logs")
    suspend fun deleteAll()
}

@Dao
interface StudyFrictionLogDao {
    @Query("SELECT * FROM study_friction_logs ORDER BY time DESC")
    fun observeAll(): Flow<List<StudyFrictionLogEntity>>

    @Query("SELECT * FROM study_friction_logs ORDER BY time DESC")
    suspend fun getAll(): List<StudyFrictionLogEntity>

    @Query("SELECT * FROM study_friction_logs WHERE id = :id")
    suspend fun getById(id: java.util.UUID): StudyFrictionLogEntity?

    @Upsert
    suspend fun upsert(entity: StudyFrictionLogEntity)

    @Delete
    suspend fun delete(entity: StudyFrictionLogEntity)

    @Query("DELETE FROM study_friction_logs")
    suspend fun deleteAll()
}

@Dao
interface SleepSessionDao {
    @Query("SELECT * FROM sleep_sessions ORDER BY startTime DESC")
    fun observeAll(): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_sessions ORDER BY startTime DESC")
    suspend fun getAll(): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_sessions WHERE id = :id")
    suspend fun getById(id: java.util.UUID): SleepSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SleepSessionEntity)

    @Update
    suspend fun update(entity: SleepSessionEntity)

    @Upsert
    suspend fun upsert(entity: SleepSessionEntity)

    @Delete
    suspend fun delete(entity: SleepSessionEntity)

    @Query("DELETE FROM sleep_sessions")
    suspend fun deleteAll()
}
