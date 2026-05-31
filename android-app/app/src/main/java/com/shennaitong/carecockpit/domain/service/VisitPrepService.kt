package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.domain.model.AppSettings
import java.util.UUID

// C7 复查前准备：引导用户整理复查材料的简单 checklist（对应 iOS VisitPrepService）。
// 模板化、纯函数：根据现有数据是否齐备，给出「带哪些材料、确认哪些信息」的勾选项。
// 红线：只做组织/提醒，不做任何医疗判断或建议（R5）。

// 单条准备项（对应 iOS VisitPrepItem）。
// id 用文案派生的确定性 UUID，保证 UI 勾选状态稳定、双端一致。
data class VisitPrepItem(
    val id: UUID,
    val text: String,
    // 是否已满足（由现有数据推断的默认勾选，用户可改）。
    val isDone: Boolean = false
)

object VisitPrepService {

    private fun deterministicId(text: String): UUID =
        UUID.nameUUIDFromBytes("visitprep|$text".toByteArray(Charsets.UTF_8))

    private fun item(text: String, isDone: Boolean = false): VisitPrepItem =
        VisitPrepItem(id = deterministicId(text), text = text, isDone = isDone)

    // 生成复查前 checklist。
    // hasExportReady：是否已生成/准备好复查包（导出过 MD/PDF）。
    // hasQuestionList：是否已勾选问诊清单。
    // settings：用于判断紧急联系人/医生备注是否已填（已填即默认勾选，提示可核对）。
    fun generate(
        hasExportReady: Boolean,
        hasQuestionList: Boolean,
        settings: AppSettings?
    ): List<VisitPrepItem> {
        val hasEmergencyContact = !settings?.emergencyContactPhone.isNullOrBlank()
        val hasDoctorNote = !settings?.doctorNote.isNullOrBlank()

        return listOf(
            item("整理这段时间的复查包（状态、用药、睡眠、发作摘要）", isDone = hasExportReady),
            item("勾选想问医生的问题清单", isDone = hasQuestionList),
            item("确认当前在用的药物名称和剂量是最新的"),
            item("核对紧急联系人信息是否填好", isDone = hasEmergencyContact),
            item("回顾医生上次的交代或注意事项", isDone = hasDoctorNote),
            item("带上医保卡、就诊卡等就诊证件"),
            item("记下复查的时间和地点")
        )
    }
}
