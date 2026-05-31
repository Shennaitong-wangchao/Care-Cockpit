package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// 对应 iOS Models/AnxietyEpisode.swift。焦虑/惊恐发作记录。
// symptoms/triggers/copingActions 用 Converters 以 JSON 串存储（对应 SwiftData 的 *JSON 私有字段）。
@Entity(tableName = "anxiety_episodes")
data class AnxietyEpisodeEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val startTime: Instant = Instant.now(),
    val endTime: Instant? = null,
    val intensity: Int = 5,
    val symptoms: List<String> = emptyList(),
    val triggers: List<String> = emptyList(),
    val copingActions: List<String> = emptyList(),
    val medicationTaken: Boolean = false,
    val note: String = "",
    // 自由标签（服务 B6），走现有 List<String> TypeConverter。旧库迁移默认空列表。
    val tags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)
