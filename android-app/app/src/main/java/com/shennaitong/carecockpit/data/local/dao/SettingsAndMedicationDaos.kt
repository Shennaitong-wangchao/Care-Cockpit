package com.shennaitong.carecockpit.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.shennaitong.carecockpit.data.local.entity.AppSettingsEntity
import com.shennaitong.carecockpit.data.local.entity.DoseChangeEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemWithDoses
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings")
    suspend fun getAll(): List<AppSettingsEntity>

    @Upsert
    suspend fun upsert(entity: AppSettingsEntity)

    @Delete
    suspend fun delete(entity: AppSettingsEntity)

    @Query("DELETE FROM app_settings")
    suspend fun deleteAll()
}

@Dao
interface MedicationItemDao {
    @Transaction
    @Query("SELECT * FROM medication_items ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllWithDoses(): Flow<List<MedicationItemWithDoses>>

    @Transaction
    @Query("SELECT * FROM medication_items ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllWithDoses(): List<MedicationItemWithDoses>

    @Transaction
    @Query("SELECT * FROM medication_items WHERE id = :id")
    suspend fun getWithDoses(id: UUID): MedicationItemWithDoses?

    @Query("SELECT * FROM medication_items ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllItems(): List<MedicationItemEntity>

    @Upsert
    suspend fun upsertItem(entity: MedicationItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoseChange(entity: DoseChangeEntity)

    @Upsert
    suspend fun upsertDoseChange(entity: DoseChangeEntity)

    @Delete
    suspend fun deleteItem(entity: MedicationItemEntity)

    @Query("DELETE FROM medication_items")
    suspend fun deleteAllItems()

    @Query("SELECT * FROM dose_changes WHERE itemId = :itemId ORDER BY changedAt ASC")
    suspend fun dosesForItem(itemId: UUID): List<DoseChangeEntity>

    // 对应 iOS MedicationItem.applyDose：仅当新值与最近一条历史不同才追加 DoseChange，避免重复存档。
    @Transaction
    suspend fun applyDose(item: MedicationItemEntity, newDose: String, at: java.time.Instant) {
        val trimmed = newDose.trim()
        upsertItem(item.copy(currentDose = trimmed, updatedAt = at))
        val last = dosesForItem(item.id).lastOrNull()
        if (last?.dose == trimmed) return
        insertDoseChange(DoseChangeEntity(dose = trimmed, changedAt = at, itemId = item.id))
    }
}
