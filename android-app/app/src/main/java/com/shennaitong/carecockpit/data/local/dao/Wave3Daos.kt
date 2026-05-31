package com.shennaitong.carecockpit.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.shennaitong.carecockpit.data.local.entity.EmergencyInfoCardEntity
import com.shennaitong.carecockpit.data.local.entity.ExportProfileEntity
import com.shennaitong.carecockpit.data.local.entity.SafetyCardEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

// Wave 3 新模型 DAO（D5 / D6 / C4）。observeXxx 用 Flow 对应 SwiftUI @Query 实时刷新；
// getAll 一次性读取供导出/备份用；insert(REPLACE) 供备份导入按 id 覆盖写入。

@Dao
interface SafetyCardDao {
    @Query("SELECT * FROM safety_cards ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<SafetyCardEntity>>

    @Query("SELECT * FROM safety_cards ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAll(): List<SafetyCardEntity>

    @Query("SELECT * FROM safety_cards WHERE id = :id")
    suspend fun getById(id: UUID): SafetyCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SafetyCardEntity)

    @Upsert
    suspend fun upsert(entity: SafetyCardEntity)

    @Delete
    suspend fun delete(entity: SafetyCardEntity)

    @Query("DELETE FROM safety_cards")
    suspend fun deleteAll()
}

@Dao
interface EmergencyInfoCardDao {
    @Query("SELECT * FROM emergency_info_cards ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<EmergencyInfoCardEntity>>

    @Query("SELECT * FROM emergency_info_cards ORDER BY updatedAt DESC")
    suspend fun getAll(): List<EmergencyInfoCardEntity>

    @Query("SELECT * FROM emergency_info_cards WHERE id = :id")
    suspend fun getById(id: UUID): EmergencyInfoCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: EmergencyInfoCardEntity)

    @Upsert
    suspend fun upsert(entity: EmergencyInfoCardEntity)

    @Delete
    suspend fun delete(entity: EmergencyInfoCardEntity)

    @Query("DELETE FROM emergency_info_cards")
    suspend fun deleteAll()
}

@Dao
interface ExportProfileDao {
    @Query("SELECT * FROM export_profiles ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ExportProfileEntity>>

    @Query("SELECT * FROM export_profiles ORDER BY createdAt ASC")
    suspend fun getAll(): List<ExportProfileEntity>

    @Query("SELECT * FROM export_profiles WHERE id = :id")
    suspend fun getById(id: UUID): ExportProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExportProfileEntity)

    @Upsert
    suspend fun upsert(entity: ExportProfileEntity)

    @Delete
    suspend fun delete(entity: ExportProfileEntity)

    @Query("DELETE FROM export_profiles")
    suspend fun deleteAll()
}
