package com.shennaitong.carecockpit.domain.model

import java.time.Instant
import java.util.UUID

// Wave 3 新增领域模型（D5 安全卡片 / D6 离线急救信息卡 / C4 导出档案）。
// 与 Room Entity 一一对应，字段名/语义逐字段对齐 iOS Models/SafetyCard.swift、
// EmergencyInfoCard.swift、ExportProfile.swift，保证双端备份互通（R9）。

// 导出受众（服务 C4 多受众导出）：医生 / 家长 / 自己。
// 备份 JSON 用小写英文原始值，双端对齐（与 SleepSource 同范式）。对应 iOS ExportAudience。
enum class ExportAudience(val rawValue: String) {
    DOCTOR("doctor"),
    FAMILY("family"),
    MYSELF("myself");

    // UI 展示名（与 iOS displayName 逐字一致）。
    val displayName: String
        get() = when (this) {
            DOCTOR -> "医生"
            FAMILY -> "家长"
            MYSELF -> "自己"
        }

    companion object {
        // 解码未知/缺失值时回退到 myself（最保守、信息最全的本人视角），兼容旧/脏数据，避免整对象加载失败。
        fun decode(rawValue: String?): ExportAudience =
            entries.firstOrNull { it.rawValue == rawValue } ?: MYSELF
    }
}

// 脱敏档位（服务 C4）：三档，对应不同的 ExportRedactionOptions 组合（具体映射在 Service 层）。
// minimal 不脱敏（自己看）/ standard 适度脱敏（家长）/ strict 最强脱敏（对外分享）。对应 iOS RedactionLevel。
enum class RedactionLevel(val rawValue: String) {
    MINIMAL("minimal"),
    STANDARD("standard"),
    STRICT("strict");

    // UI 展示名（与 iOS displayName 逐字一致）。
    val displayName: String
        get() = when (this) {
            MINIMAL -> "不脱敏"
            STANDARD -> "适度脱敏"
            STRICT -> "最强脱敏"
        }

    companion object {
        // 解码未知/缺失值时回退到 standard（中间档最安全），兼容旧/脏数据。
        fun decode(rawValue: String?): RedactionLevel =
            entries.firstOrNull { it.rawValue == rawValue } ?: STANDARD
    }
}

// 安全计划增强（服务 D5）：把原本单一的 SafetyPlanDTO 拆成多张可独立编辑的卡片。
// 每张卡有标题、正文，可挂触发场景标签做分组，并按 sortOrder 排序。对应 iOS SafetyCard。
data class SafetyCard(
    val id: UUID = UUID.randomUUID(),
    val title: String = "",
    val content: String = "",
    // 触发场景标签（如「考试前」「睡不着」），用户自由文本，不预设语义。
    val triggerTags: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = Instant.now()
)

// 离线急救信息卡（服务 D6）：病史、过敏、当前用药、紧急联系人，完全本地、危机时离线可用。
// 这是用户自己填的应急信息，不是医疗诊断或治疗建议（守 R5/R7）。对应 iOS EmergencyInfoCard。
data class EmergencyInfoCard(
    val id: UUID = UUID.randomUUID(),
    val medicalHistory: String = "",
    val allergies: String = "",
    val currentMedications: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val updatedAt: Instant = Instant.now()
) {
    // 全部字段为空时视为「未填写」，UI 据此引导用户填写、不展示空卡（对应 iOS isEmpty）。
    val isEmpty: Boolean
        get() = listOf(
            medicalHistory,
            allergies,
            currentMedications,
            emergencyContactName,
            emergencyContactPhone
        ).all { it.trim().isEmpty() }
}

// 多受众导出档案（服务 C4）：把「给谁看 + 脱敏到什么程度 + 带哪些数据」存成可复用的配置，
// 驱动 AD4 插件化导出管线。完全本地；备份需含 ExportProfile。对应 iOS ExportProfile。
data class ExportProfile(
    val id: UUID = UUID.randomUUID(),
    val audience: ExportAudience = ExportAudience.MYSELF,
    val redactionLevel: RedactionLevel = RedactionLevel.STANDARD,
    // 包含的数据类型标识（如 "anxiety"/"sleep"/"medication"）。
    val includedDataTypes: List<String> = emptyList(),
    val createdAt: Instant = Instant.now()
)
