package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// 对应 iOS Models/DailyCheckIn.swift。每日状态打卡。
@Entity(tableName = "daily_check_ins")
data class DailyCheckInEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val date: Instant = Instant.now(),
    val moodScore: Int = 5,
    val anxietyScore: Int = 5,
    val energyScore: Int = 5,
    val sleepHours: Double = 7.0,
    val sleepQuality: Int = 5,
    val bodyStatus: String? = null,
    val startupDifficulty: Int = 5,
    val note: String = "",
    // 自由标签（服务 B6），走现有 List<String> TypeConverter。旧库迁移默认空列表。
    val tags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)
