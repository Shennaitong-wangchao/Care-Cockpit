package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.domain.model.HealthDataConsent
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID

// 对应 iOS DTO/BackupDTO.swift 的各记录 DTO。字段名与 iOS 完全一致，保证两端备份文件互通。
// 时间统一用 ISO8601 序列化器；UUID 用大写字符串。可空与默认值对齐 iOS decodeIfPresent 行为。

@Serializable
data class DailyCheckInBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    @Serializable(with = InstantIso8601Serializer::class) val date: Instant,
    val moodScore: Int,
    val anxietyScore: Int,
    val energyScore: Int,
    val sleepHours: Double,
    val sleepQuality: Int,
    val bodyStatus: String? = null,
    val startupDifficulty: Int,
    val note: String,
    // v5 新增：自由标签（服务 B6）。缺字段默认空列表，兼容旧备份（对齐 iOS decodeIfPresent ?? []）。
    val tags: List<String> = emptyList(),
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null
)

@Serializable
data class AnxietyEpisodeBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    @Serializable(with = InstantIso8601Serializer::class) val startTime: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val endTime: Instant? = null,
    val intensity: Int,
    val symptoms: List<String>,
    val triggers: List<String>,
    val copingActions: List<String>,
    val medicationTaken: Boolean,
    val note: String,
    // v5 新增：自由标签（服务 B6）。缺字段默认空列表，兼容旧备份。
    val tags: List<String> = emptyList(),
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null
)

@Serializable
data class MedicationLogBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    @Serializable(with = InstantIso8601Serializer::class) val time: Instant,
    val medicineName: String,
    val doseText: String,
    val reason: String,
    val effectOnsetMinutes: Int? = null,
    val sedationLevel: Int,
    val sedationDurationHours: Double? = null,
    val sideEffects: List<String>,
    val note: String,
    // v5 新增：自由标签（服务 B6）。缺字段默认空列表，兼容旧备份。
    val tags: List<String> = emptyList(),
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null
)

@Serializable
data class StudyFrictionLogBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    @Serializable(with = InstantIso8601Serializer::class) val time: Instant,
    val subject: String? = null,
    val plannedTask: String,
    val frictionTypes: List<String>,
    val minimumNextStep: String,
    val completedMinimumStep: Boolean,
    val note: String,
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null
)

@Serializable
data class SleepSessionBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    @Serializable(with = InstantIso8601Serializer::class) val startTime: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val endTime: Instant? = null,
    val durationMinutes: Int? = null,
    val sleepType: String,
    val sleepQuality: Int,
    val wakeEnergy: Int,
    val wakeMood: Int,
    val preSleepState: List<String>,
    val afterWakeState: List<String>,
    val relatedMedication: Boolean,
    val relatedAnxiety: Boolean,
    val relatedIllness: Boolean,
    val note: String,
    val isSampleData: Boolean? = null,
    // v5 新增：A1 导入去重三件套。备份 JSON 用小写枚举名字符串（"manual"/"healthImport"），双端对齐。
    // 缺字段默认 "manual"，兼容旧备份（对齐 iOS decodeIfPresent ?? .manual）。
    val source: String = "manual",
    val externalId: String? = null,
    @Serializable(with = InstantIso8601Serializer::class) val importedAt: Instant? = null,
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null
)

@Serializable
data class DoseChangeBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    val dose: String,
    @Serializable(with = InstantIso8601Serializer::class) val changedAt: Instant
)

@Serializable
data class MedicationItemBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    val name: String,
    val currentDose: String,
    val note: String,
    val isArchived: Boolean,
    val sortOrder: Int,
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null,
    val doseChanges: List<DoseChangeBackupDTO> = emptyList()
)

@Serializable
data class AppSettingsBackupDTO(
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    val doctorNote: String? = null,
    val hasAcceptedDisclaimer: Boolean,
    val isAppLockEnabled: Boolean,
    // v5 新增：健康同意开关（嵌套对象）+ 灰度标识。缺字段默认全关 / 空列表，兼容旧备份。
    val healthDataConsent: HealthDataConsent = HealthDataConsent.allDisabled,
    val featureFlags: List<String> = emptyList(),
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant
)

// MARK: - v6 新模型子 DTO（D5 / D6 / C4）。字段名与 iOS SafetyCardBackupDTO/EmergencyInfoCardBackupDTO/
// ExportProfileBackupDTO 完全一致，保证两端备份文件互通。缺字段默认值对齐 iOS decodeIfPresent。

// 安全卡片备份 DTO（服务 D5）。triggerTags 缺失即取 []，sortOrder 缺失即取 0。
@Serializable
data class SafetyCardBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    val title: String,
    val content: String,
    val triggerTags: List<String> = emptyList(),
    val sortOrder: Int = 0,
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant? = null
)

// 离线急救信息卡备份 DTO（服务 D6）。所有文本字段缺失即取空串。
@Serializable
data class EmergencyInfoCardBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    val medicalHistory: String = "",
    val allergies: String = "",
    val currentMedications: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant
)

// 导出档案备份 DTO（服务 C4）。audience/redactionLevel 用小写字符串，未知值经枚举 decode 兜底（在 mapper 层）。
// 缺失即取各自默认（"myself" / "standard"），includedDataTypes 缺失即取 []。
@Serializable
data class ExportProfileBackupDTO(
    @Serializable(with = UuidStringSerializer::class) val id: UUID,
    val audience: String = "myself",
    val redactionLevel: String = "standard",
    val includedDataTypes: List<String> = emptyList(),
    @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant
)

@Serializable
data class BackupRecordCounts(
    val dailyCheckIns: Int,
    val anxietyEpisodes: Int,
    val medicationLogs: Int,
    val studyFrictionLogs: Int,
    val sleepSessions: Int = 0,
    val medicationItems: Int = 0
) {
    val total: Int
        get() = dailyCheckIns + anxietyEpisodes + medicationLogs + studyFrictionLogs + sleepSessions + medicationItems
}

@Serializable
data class BackupMetadata(
    val appName: String,
    val backupVersion: Int,
    @Serializable(with = InstantIso8601Serializer::class) val exportedAt: Instant,
    val appBuildVersion: String? = null,
    val schemaVersion: Int,
    val deviceName: String? = null,
    val recordCounts: BackupRecordCounts,
    val checksum: String? = null
)
