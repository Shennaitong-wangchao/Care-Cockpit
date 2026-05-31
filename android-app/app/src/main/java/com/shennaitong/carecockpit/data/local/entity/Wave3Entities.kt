package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// Wave 3 新增 Room 实体（D5 / D6 / C4）。字段名/语义逐字段对齐 iOS @Model：
// SafetyCard.swift、EmergencyInfoCard.swift、ExportProfile.swift。
// List<String> 走现有 Converters.stringListToJson；枚举存 String 原始值（与 SleepSource 同范式）。

// 对应 iOS SafetyCard（服务 D5 安全卡片）。
@Entity(tableName = "safety_cards")
data class SafetyCardEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val title: String = "",
    val content: String = "",
    // 触发场景标签，复用 List<String> TypeConverter（存 JSON 串），旧库迁移默认 "[]"。
    val triggerTags: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)

// 对应 iOS EmergencyInfoCard（服务 D6 离线急救信息卡）。完全本地、危机时离线可用。
@Entity(tableName = "emergency_info_cards")
data class EmergencyInfoCardEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val medicalHistory: String = "",
    val allergies: String = "",
    val currentMedications: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val updatedAt: Instant = Instant.now()
)

// 对应 iOS ExportProfile（服务 C4 多受众导出）。
// audience/redactionLevel 存枚举名字符串（"doctor"/"family"/"myself"、"minimal"/"standard"/"strict"），
// 解码未知值在 mapper 层回退；旧库迁移默认各自最保守值。
@Entity(tableName = "export_profiles")
data class ExportProfileEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val audience: String = "myself",
    val redactionLevel: String = "standard",
    // 包含的数据类型标识，复用 List<String> TypeConverter，旧库迁移默认 "[]"。
    val includedDataTypes: List<String> = emptyList(),
    val createdAt: Instant = Instant.now()
)
