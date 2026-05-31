package com.shennaitong.carecockpit.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

// 领域模型层：与 Room Entity 一一对应，但承载计算属性与业务语义，供 UI/服务使用。
// 这样 domain/服务逻辑不直接依赖 Room 注解类型，便于纯 JVM 单测（对应 iOS 服务层吃 @Model 的方式）。

// 睡眠记录来源：manual 手录 / healthImport 健康框架导入。
// 备份 JSON 用小写字符串原始值，双端对齐（见 WAVE0_CONTRACT §1.1，对应 iOS SleepSource）。
enum class SleepSource(val rawValue: String) {
    MANUAL("manual"),
    HEALTH_IMPORT("healthImport");

    companion object {
        // 解码未知/缺失值时回退到 manual，兼容旧数据与脏数据，避免整对象加载失败。
        fun decode(rawValue: String?): SleepSource =
            entries.firstOrNull { it.rawValue == rawValue } ?: MANUAL
    }
}

// 健康数据各类型的用户同意开关（服务 A1/A2，守 R1：默认全关、显式开启）。
// 对应 iOS HealthDataConsent。@Serializable 让它能作为嵌套对象进备份 JSON；
// 解码缺字段时各取默认 false，兼容旧备份缺字段或将来新增字段。
@Serializable
data class HealthDataConsent(
    val sleep: Boolean = false,
    val heartRate: Boolean = false,
    val hrv: Boolean = false
) {
    companion object {
        // 默认全关，作为缺省/解码失败的兜底（对应 iOS allDisabled）。
        val allDisabled = HealthDataConsent()
    }
}

// HealthDataConsent <-> JSON 字符串列的编解码（对应 iOS HealthDataConsentCoding）。
// 解码失败/空串回退到全关，避免脏数据导致对象加载崩溃。Entity 存字符串列，domain 用结构化类型。
object HealthDataConsentCoding {
    // ignoreUnknownKeys：将来新增同意项时旧数据仍可解。
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(value: String?): HealthDataConsent {
        if (value.isNullOrEmpty()) return HealthDataConsent.allDisabled
        return try {
            json.decodeFromString(HealthDataConsent.serializer(), value)
        } catch (e: Exception) {
            HealthDataConsent.allDisabled
        }
    }

    fun encode(consent: HealthDataConsent): String =
        try {
            json.encodeToString(HealthDataConsent.serializer(), consent)
        } catch (e: Exception) {
            "{}"
        }
}

data class DailyCheckIn(
    val id: UUID = UUID.randomUUID(),
    val date: Instant = Instant.now(),
    val moodScore: Int = 5,
    val anxietyScore: Int = 5,
    val energyScore: Int = 5,
    val sleepHours: Double = 7.0,
    val sleepQuality: Int = 5,
    val bodyStatus: String? = null,
    val startupDifficulty: Int = 5,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

data class AnxietyEpisode(
    val id: UUID = UUID.randomUUID(),
    val startTime: Instant = Instant.now(),
    val endTime: Instant? = null,
    val intensity: Int = 5,
    val symptoms: List<String> = emptyList(),
    val triggers: List<String> = emptyList(),
    val copingActions: List<String> = emptyList(),
    val medicationTaken: Boolean = false,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)

data class MedicationLog(
    val id: UUID = UUID.randomUUID(),
    val time: Instant = Instant.now(),
    val medicineName: String = "",
    val doseText: String = "按医嘱",
    val reason: String = "医生安排",
    val effectOnsetMinutes: Int? = null,
    val sedationLevel: Int = 0,
    val sedationDurationHours: Double? = null,
    val sideEffects: List<String> = emptyList(),
    val note: String = "",
    val tags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)

data class StudyFrictionLog(
    val id: UUID = UUID.randomUUID(),
    val time: Instant = Instant.now(),
    val subject: String? = null,
    val plannedTask: String = "",
    val frictionTypes: List<String> = emptyList(),
    val minimumNextStep: String = "只打开书",
    val completedMinimumStep: Boolean = false,
    val note: String = "",
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)

data class SleepSession(
    val id: UUID = UUID.randomUUID(),
    val startTime: Instant = Instant.now(),
    val endTime: Instant? = null,
    val durationMinutes: Int? = null,
    val sleepType: String = "夜间睡眠",
    val sleepQuality: Int = 5,
    val wakeEnergy: Int = 5,
    val wakeMood: Int = 5,
    val preSleepState: List<String> = emptyList(),
    val afterWakeState: List<String> = emptyList(),
    val relatedMedication: Boolean = false,
    val relatedAnxiety: Boolean = false,
    val relatedIllness: Boolean = false,
    val note: String = "",
    val isSampleData: Boolean? = null,
    // A1 睡眠导入去重三件套（对齐 WAVE0_CONTRACT §1.1 与 iOS SleepSession）。
    val source: SleepSource = SleepSource.MANUAL,
    val externalId: String? = null,
    val importedAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
) {
    // 对应 iOS effectiveDurationMinutes。
    val effectiveDurationMinutes: Int?
        get() = if (endTime != null) {
            maxOf(0, ((endTime.toEpochMilli() - startTime.toEpochMilli()) / 60_000).toInt())
        } else {
            durationMinutes
        }
}

data class AppSettings(
    val id: UUID = UUID.randomUUID(),
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    val doctorNote: String? = null,
    val hasAcceptedDisclaimer: Boolean = false,
    val isAppLockEnabled: Boolean? = false,
    // 健康数据同意开关（结构化），mapper 负责与 Entity 的 JSON 字符串列互转。
    val healthDataConsent: HealthDataConsent = HealthDataConsent.allDisabled,
    // 已开启的灰度模块标识（AD5）。
    val featureFlags: List<String> = emptyList(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

data class DoseChange(
    val id: UUID = UUID.randomUUID(),
    val dose: String = "",
    val changedAt: Instant = Instant.now(),
    val itemId: UUID? = null
)

data class MedicationItem(
    val id: UUID = UUID.randomUUID(),
    val name: String = "",
    val currentDose: String = "",
    val note: String = "",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now(),
    val doseChanges: List<DoseChange> = emptyList()
) {
    val sortedDoseHistory: List<DoseChange>
        get() = doseChanges.sortedBy { it.changedAt }

    val firstDose: String?
        get() = sortedDoseHistory.firstOrNull()?.dose
}
