package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// 对应 iOS Models/MedicationLog.swift。单次用药事件记录。
@Entity(tableName = "medication_logs")
data class MedicationLogEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val time: Instant = Instant.now(),
    val medicineName: String = "",
    val doseText: String = "按医嘱",
    val reason: String = "医生安排",
    val effectOnsetMinutes: Int? = null,
    val sedationLevel: Int = 0,
    val sedationDurationHours: Double? = null,
    val sideEffects: List<String> = emptyList(),
    val note: String = "",
    // 自由标签（服务 B6），走现有 List<String> TypeConverter。旧库迁移默认空列表。
    val tags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)
