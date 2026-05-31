package com.shennaitong.carecockpit.domain.model

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.data.backup.InstantIso8601Serializer
import kotlinx.serialization.Serializable
import java.time.Instant

// 对应 iOS Services/Safety/SafetyPlanDTO.swift。用户自定义的应急信息卡。
// iOS 存 UserDefaults 并可嵌入备份；这里用 kotlinx.serialization，字段名与 iOS 完全一致以保证备份互通。
@Serializable
data class SafetyPlanDTO(
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val doctorOrHospitalNote: String = "",
    val neededHelpDuringAnxiety: String = "",
    val helpfulCalmingActions: String = "",
    val unwantedActions: String = "",
    val urgentContactSignals: String = "",
    val groundingSteps: String = "慢慢呼气；说出 5 个看到的东西；摸到一个稳定物体；联系可信任的人。",
    val safetySentence: String = "这是一阵状态波动，我可以先求助，不需要独自硬撑。",
    @Serializable(with = InstantIso8601Serializer::class)
    val updatedAt: Instant = Instant.now()
) {
    val isEmpty: Boolean
        get() = listOf(
            emergencyContactName,
            emergencyContactPhone,
            doctorOrHospitalNote,
            neededHelpDuringAnxiety,
            helpfulCalmingActions,
            unwantedActions,
            urgentContactSignals,
            groundingSteps,
            safetySentence
        ).all { it.trim().isEmpty() }

    fun exportText(redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE): String {
        val phone = if (redactionOptions.hidesEmergencyPhone && emergencyContactPhone.isNotEmpty()) {
            "已隐藏"
        } else {
            emergencyContactPhone.emptyFallback()
        }
        val lines = listOf(
            "# Care Cockpit 安全计划",
            "",
            "这是你自己填的应急信息卡，不是医疗诊断或治疗建议。紧急情况请联系家人、医生或急救。",
            "",
            "## 紧急联系人",
            "- 姓名：${emergencyContactName.emptyFallback()}",
            "- 电话：$phone",
            "",
            "## 医生/医院备注",
            doctorOrHospitalNote.emptyFallback(),
            "",
            "## 我焦虑发作时通常需要什么帮助",
            neededHelpDuringAnxiety.emptyFallback(),
            "",
            "## 对我有效的安抚方式",
            helpfulCalmingActions.emptyFallback(),
            "",
            "## 我不希望别人怎么做",
            unwantedActions.emptyFallback(),
            "",
            "## 出现哪些情况需要立刻联系家人/医生/急救",
            urgentContactSignals.emptyFallback(),
            "",
            "## 常用呼吸 / grounding 步骤",
            groundingSteps.emptyFallback(),
            "",
            "## 自定义安全句子",
            safetySentence.emptyFallback(),
            "",
            AppConstants.URGENT_HELP_NOTICE
        )
        return lines.joinToString("\n")
    }

    private fun String.emptyFallback(): String {
        val trimmed = trim()
        return if (trimmed.isEmpty()) "未填写" else trimmed
    }
}

// 对应 iOS Services/Notifications/ReminderSettingsDTO.swift。本地提醒设置，默认全关。
// weeklyWeekday 沿用 iOS/Apple 口径：1=周日 … 7=周六。
@Serializable
data class ReminderSettingsDTO(
    val isDailyCheckInEnabled: Boolean = false,
    val dailyHour: Int = 20,
    val dailyMinute: Int = 30,
    val isWeeklyReviewEnabled: Boolean = false,
    val weeklyWeekday: Int = 1,
    val weeklyHour: Int = 19,
    val weeklyMinute: Int = 0,
    val isDoctorVisitReminderEnabled: Boolean = false,
    @Serializable(with = InstantIso8601Serializer::class)
    val doctorVisitDate: Instant? = null
)
