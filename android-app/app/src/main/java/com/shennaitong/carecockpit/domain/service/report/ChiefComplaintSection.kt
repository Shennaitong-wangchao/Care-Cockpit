package com.shennaitong.carecockpit.domain.service.report

import com.shennaitong.carecockpit.domain.service.ReportFormatting as F

// C1 临床摘要结构：报告开头新增一节「主诉摘要」，给医生 30 秒抓重点（对应 iOS ChiefComplaintSection）。
// 纯描述 + 转介口吻，守 R5/R6：不下诊断、不连因果、不给用药增减建议。
// 仅在临床增强管线启用（默认管线不含此节，保证旧测试输出不变）。
object ChiefComplaintSection : ReportSection {
    override val id = "chief_complaint"

    override fun render(context: ReportContext): List<String> = with(context) {
        val lines = mutableListOf("## 主诉摘要")

        // 一句话覆盖时间窗与总体记录量，方便医生快速定位。
        lines.add("- 时间范围：${range.title}，共记录焦虑发作 $episodeCount 次、用药 $medicationCount 次、状态 ${scopedCheckIns.size} 条、启动困难 ${scopedFrictions.size} 条、睡眠 ${scopedSleepSessions.size} 段。")

        // 焦虑强度概览（纯数字，不评价）。
        if (episodeCount > 0) {
            lines.add("- 焦虑发作最高强度 $maxIntensity/10，平均 ${F.formatNumber(averageIntensity)}/10。")
            topTriggers.firstOrNull()?.let {
                lines.add("- 记录中较常出现的触发因素是「${it.first}」（${it.second} 次）。")
            }
        } else {
            lines.add("- 这段时间没有记录到焦虑/惊恐发作。")
        }

        // 用药后困倦/乏力提示（转介口吻）。
        if (fatigueRelatedCount > 0) {
            lines.add("- 用药后困倦或乏力记录了 $fatigueRelatedCount 次，复诊时可以和医生说说。")
        }

        // 睡眠概览（纯描述）。
        if (sleepStats.sessionCount > 0) {
            lines.add("- 平均每日睡眠约 ${F.formatNumber(sleepStats.averageDailyTotalHours)} 小时，白天睡眠 ${sleepStats.daytimeSessionCount} 次。")
        }

        lines.add("- 以下为按临床沟通顺序整理的明细，仅供复查参考，不构成诊断或用药建议。")
        return lines
    }
}
