package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.util.UUID

// 对应 iOS Models/SleepSession.swift。独立睡眠片段记录。
@Entity(tableName = "sleep_sessions")
data class SleepSessionEntity(
    @PrimaryKey val id: UUID = UUID.randomUUID(),
    val startTime: Instant = Instant.now(),
    val endTime: Instant? = null,
    // 有 endTime 时不存 durationMinutes（由 effectiveDurationMinutes 实时算），避免两者矛盾。
    // 仅当用户只填时长、没填结束时间时才存。构造工厂 create() 负责执行该约束。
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
    // source 存 SleepSource 枚举名（"manual"/"healthImport"）；旧库迁移默认 "manual"。
    val source: String = "manual",
    // 健康数据原始唯一 ID，作为去重键；手录为 null。
    val externalId: String? = null,
    // 导入时间，手录为 null。
    val importedAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
) {
    // 对应 iOS effectiveDurationMinutes：有结束时间则按时间差算，否则回退到存储的 durationMinutes。
    // 非构造参数 + 自定义 getter，Room 自动忽略，不进表。
    val effectiveDurationMinutes: Int?
        get() = if (endTime != null) {
            maxOf(0, ((endTime.toEpochMilli() - startTime.toEpochMilli()) / 60_000).toInt())
        } else {
            durationMinutes
        }

    companion object {
        // 对应 iOS init 里 `durationMinutes = endTime == nil ? durationMinutes : nil` 的约束。
        fun create(
            id: UUID = UUID.randomUUID(),
            startTime: Instant = Instant.now(),
            endTime: Instant? = null,
            durationMinutes: Int? = null,
            sleepType: String = "夜间睡眠",
            sleepQuality: Int = 5,
            wakeEnergy: Int = 5,
            wakeMood: Int = 5,
            preSleepState: List<String> = emptyList(),
            afterWakeState: List<String> = emptyList(),
            relatedMedication: Boolean = false,
            relatedAnxiety: Boolean = false,
            relatedIllness: Boolean = false,
            note: String = "",
            isSampleData: Boolean? = null,
            source: String = "manual",
            externalId: String? = null,
            importedAt: Instant? = null,
            createdAt: Instant = Instant.now(),
            updatedAt: Instant? = Instant.now()
        ): SleepSessionEntity = SleepSessionEntity(
            id = id,
            startTime = startTime,
            endTime = endTime,
            durationMinutes = if (endTime == null) durationMinutes else null,
            sleepType = sleepType,
            sleepQuality = sleepQuality,
            wakeEnergy = wakeEnergy,
            wakeMood = wakeMood,
            preSleepState = preSleepState,
            afterWakeState = afterWakeState,
            relatedMedication = relatedMedication,
            relatedAnxiety = relatedAnxiety,
            relatedIllness = relatedIllness,
            note = note,
            isSampleData = isSampleData,
            source = source,
            externalId = externalId,
            importedAt = importedAt,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}

// 对应 iOS SleepSessionOptions。睡眠类型与状态选项。
object SleepSessionOptions {
    val sleepTypes = listOf("夜间睡眠", "午睡", "白天补觉", "药后睡眠", "焦虑后恢复", "身体不适休息", "其他")
    val daytimeSleepTypes = listOf("午睡", "白天补觉", "药后睡眠", "焦虑后恢复", "身体不适休息")
    val preSleepStates =
        listOf("困倦", "焦虑", "情绪低落", "药后困", "感冒/身体不适", "头痛", "学习后疲劳", "无明显原因", "其他")
    val afterWakeStates =
        listOf("清醒", "仍然困", "头昏", "情绪好转", "焦虑下降", "焦虑仍在", "更疲惫", "启动困难", "其他")

    fun isDaytimeSleepType(value: String): Boolean = daytimeSleepTypes.contains(value)
}
