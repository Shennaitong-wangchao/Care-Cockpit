package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import java.time.Instant
import java.util.UUID

// 安全计划增强（服务 D5）：把旧的单一 SafetyPlanDTO 的叙述字段拆成多张可独立编辑的 SafetyCard。
// 纯函数、可测，便于「首次进入多卡片页时自动迁移旧计划」。
// 双端对齐契约（R9）：iOS 同名 SafetyCardMigration 须用**完全一致的卡片标题、triggerTags、字段顺序**。
//   - 紧急联系人姓名/电话不在此迁移（它们是联系方式，归 AppSettings / EmergencyInfoCard，不是安全卡正文）。
//   - 仅迁移有内容（trim 后非空）的字段；空字段不生成卡片，避免一堆空卡。
//   - sortOrder 按下方固定顺序 0,1,2… 递增，保证两端排序一致。
object SafetyCardMigration {

    // 单条迁移规则：旧字段取值 + 目标卡标题 + 触发场景标签。顺序即迁移后排序。
    private data class Rule(
        val title: String,
        val triggerTags: List<String>,
        val extract: (SafetyPlanDTO) -> String
    )

    // 迁移规则表。标题/标签为预审文案，不含因果或医疗建议措辞（守 R5/R6）。
    // 两端必须逐字一致。
    private val rules: List<Rule> = listOf(
        Rule("医生/医院备注", listOf("就医")) { it.doctorOrHospitalNote },
        Rule("我焦虑发作时通常需要什么帮助", listOf("焦虑发作")) { it.neededHelpDuringAnxiety },
        Rule("对我有效的安抚方式", listOf("焦虑发作")) { it.helpfulCalmingActions },
        Rule("我不希望别人怎么做", listOf("焦虑发作")) { it.unwantedActions },
        Rule("出现哪些情况需要立刻联系家人/医生/急救", listOf("需要求助")) { it.urgentContactSignals },
        Rule("常用呼吸 / grounding 步骤", listOf("需要求助")) { it.groundingSteps },
        Rule("自定义安全句子", listOf("需要求助")) { it.safetySentence }
    )

    // 把旧单一计划转成多张安全卡。空字段跳过；createdAt/updatedAt 用传入的 now（可注入便于测试）。
    fun migrate(plan: SafetyPlanDTO, now: Instant = Instant.now()): List<SafetyCard> {
        var order = 0
        return rules.mapNotNull { rule ->
            val content = rule.extract(plan).trim()
            if (content.isEmpty()) {
                null
            } else {
                SafetyCard(
                    id = UUID.randomUUID(),
                    title = rule.title,
                    content = content,
                    triggerTags = rule.triggerTags,
                    sortOrder = order++,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
    }
}
