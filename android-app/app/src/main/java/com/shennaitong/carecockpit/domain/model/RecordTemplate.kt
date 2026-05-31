package com.shennaitong.carecockpit.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

// A8 模板与一键复用（契约 WS-4.5）。把高频记录（如固定睡前用药、典型发作组合）存成模板，新建表单一键带出。
// 首版不进备份（契约明示「可不进备份」）：本模型不写入备份 DTO，仅本机持久化（DataStore，见 RecordTemplateStore）。
// 逐字段对齐 iOS Models/RecordTemplate.swift（R9）：kind 枚举 + name + payload JSON。
// 设计：模型只存「类型 + 名称 + 负载 JSON」，负载语义由纯结构体 RecordTemplatePayload 承载，便于单测编解码与「带出」。

// 模板对应的记录类型。原始值用小写英文，与 iOS RecordTemplateKind 逐项对齐（与 SleepSource 风格一致）。
enum class RecordTemplateKind(val rawValue: String) {
    MEDICATION("medication"),       // 用药记录
    ANXIETY_EPISODE("anxietyEpisode"); // 焦虑/惊恐发作

    val displayName: String
        get() = when (this) {
            MEDICATION -> "用药记录"
            ANXIETY_EPISODE -> "焦虑发作"
        }

    companion object {
        // 解码未知/缺失值回退 medication（最常被模板化的类型），避免脏数据导致整对象加载失败（对齐 iOS decode）。
        fun decode(rawValue: String?): RecordTemplateKind =
            entries.firstOrNull { it.rawValue == rawValue } ?: MEDICATION
    }
}

// 模板负载：跨记录类型的可选字段并集，按 kind 取用对应字段。
// 纯 @Serializable 数据类，所有字段可空 + 默认 null，向后兼容将来新增字段（对齐 iOS RecordTemplatePayload）。
@Serializable
data class RecordTemplatePayload(
    // 用药相关
    val medicineName: String? = null,
    val doseText: String? = null,
    val reason: String? = null,
    val sideEffects: List<String>? = null,
    // 焦虑相关
    val intensity: Int? = null,
    val symptoms: List<String>? = null,
    val triggers: List<String>? = null,
    val copingActions: List<String>? = null,
    // 通用
    val note: String? = null,
    val tags: List<String>? = null
)

// 负载 <-> JSON 字符串的编解码，解码失败/空串回退空负载，避免脏数据崩溃（对齐 iOS RecordTemplatePayloadCoding）。
object RecordTemplatePayloadCoding {
    // ignoreUnknownKeys：将来新增负载字段时旧数据仍可解。
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(value: String?): RecordTemplatePayload {
        if (value.isNullOrEmpty()) return RecordTemplatePayload()
        return try {
            json.decodeFromString(RecordTemplatePayload.serializer(), value)
        } catch (e: Exception) {
            RecordTemplatePayload()
        }
    }

    fun encode(payload: RecordTemplatePayload): String =
        try {
            json.encodeToString(RecordTemplatePayload.serializer(), payload)
        } catch (e: Exception) {
            "{}"
        }
}

// 单个记录模板（领域模型）。对齐 iOS RecordTemplate @Model：id/name/kind/payload/sortOrder/时间戳。
// 存储在 DataStore（见 RecordTemplateStore），不进备份。
data class RecordTemplate(
    val id: UUID = UUID.randomUUID(),
    val name: String = "",
    val kind: RecordTemplateKind = RecordTemplateKind.MEDICATION,
    val payload: RecordTemplatePayload = RecordTemplatePayload(),
    val sortOrder: Int = 0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)
