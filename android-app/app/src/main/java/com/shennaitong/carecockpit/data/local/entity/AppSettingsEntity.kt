package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// 对应 iOS Models/AppSettings.swift。单例式应用设置。
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    val doctorNote: String? = null,
    val hasAcceptedDisclaimer: Boolean = false,
    // iOS 为 Bool?（历史兼容）；Android 侧默认 false。
    val isAppLockEnabled: Boolean? = false,
    // 健康数据各类型同意开关，存 JSON 字符串列（对齐 iOS healthDataConsentJSON）。
    // 旧库迁移默认 "{}"（解码即全关）。结构：{ "sleep": false, "heartRate": false, "hrv": false }。
    val healthDataConsent: String = "{}",
    // 已开启的灰度模块标识（AD5），复用现有 List<String> TypeConverter。旧库迁移默认空列表。
    val featureFlags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

// 对应 iOS Models/MedicationItem.swift 的 MedicationItem。药房菜单主条目。
@Entity(tableName = "medication_items")
data class MedicationItemEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val name: String = "",
    val currentDose: String = "",
    val note: String = "",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)

// 对应 iOS Models/MedicationItem.swift 的 DoseChange。单次用量变更存档。
// itemId 外键关联 MedicationItem；删除药条目时级联删除其全部用量历史（对应 .cascade）。
@Entity(
    tableName = "dose_changes",
    foreignKeys = [
        androidx.room.ForeignKey(
            entity = MedicationItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = androidx.room.ForeignKey.CASCADE
        )
    ],
    indices = [Index("itemId")]
)
data class DoseChangeEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val dose: String = "",
    val changedAt: Instant = Instant.now(),
    val itemId: UUID? = null
)
