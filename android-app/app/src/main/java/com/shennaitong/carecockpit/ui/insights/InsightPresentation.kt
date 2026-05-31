package com.shennaitong.carecockpit.ui.insights

import com.shennaitong.carecockpit.domain.insight.InsightCard
import com.shennaitong.carecockpit.domain.insight.InsightCategory
import com.shennaitong.carecockpit.domain.insight.InsightTemplates
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import java.time.LocalDate
import java.time.ZoneId

// B 桶展示层纯逻辑（无 Android 依赖，便于单测）。
// 铁律：所有展示文字只来自 InsightTemplates 渲染（R5/R6）；引擎产出的卡片在这里转成可渲染条目。
// 共现/基线卡必须带「和医生聊聊」出口（R7）。月度回顾是纯计数（B7），不评价、不连因果。
object InsightPresentation {

    // 已渲染的展示卡片：text 已是模板渲染后的最终文案，UI 直接显示，绝不再拼接。
    data class RenderedCard(
        val id: String,
        val templateId: String,
        val category: InsightCategory,
        val text: String,
        val involvedTypes: List<String>,
        // 共现/基线卡为 true：UI 上展示醒目「和医生聊聊」出口（R7 转介）。
        val showDoctorExit: Boolean
    )

    // 把引擎卡片渲染成展示条目。
    // 双重合规兜底：模板缺失 -> 跳过该卡（绝不显示 raw templateId）；
    // 万一渲染结果命中禁词（理论不该发生，模板已预审）-> 同样跳过，不显示违规文本（R6）。
    fun render(cards: List<InsightCard>, useChinese: Boolean = true): List<RenderedCard> =
        cards.mapNotNull { card ->
            val text = InsightTemplates.render(card, useChinese) ?: return@mapNotNull null
            if (InsightTemplates.containsBannedPhrase(text)) return@mapNotNull null
            RenderedCard(
                id = card.id,
                templateId = card.templateId,
                category = card.category,
                text = text,
                involvedTypes = card.involvedTypes,
                showDoctorExit = card.category == InsightCategory.COOCCURRENCE ||
                    card.category == InsightCategory.BASELINE
            )
        }

    // ---- B7 非评判式月度回顾（纯计数）----
    // 统计「自然月」内的发作记录条数：本月 [当月1号, today] vs 上一整月。
    // 归日按 startTime 在给定时区取 LocalDate（与 InsightEngine 口径一致，R9）。
    fun episodeCountInMonth(
        episodes: List<AnxietyEpisode>,
        year: Int,
        month: Int,
        zone: ZoneId
    ): Int = episodes.count { ep ->
        val d = ep.startTime.atZone(zone).toLocalDate()
        d.year == year && d.monthValue == month
    }

    // 生成月度回顾文案（B7）。纯差值描述，无因果/评价词，软措辞。
    // 数据不足（本月与上月都为 0）时返回 null：不硬凑（可降级 R12）。
    fun monthlyReviewText(thisMonthCount: Int, lastMonthCount: Int): String? {
        if (thisMonthCount == 0 && lastMonthCount == 0) return null
        val diff = thisMonthCount - lastMonthCount
        return when {
            diff < 0 -> "这个月你记录的发作（$thisMonthCount 次），比上个月少了 ${-diff} 次。"
            diff > 0 -> "这个月你记录的发作（$thisMonthCount 次），比上个月多了 $diff 次。"
            else -> "这个月你记录的发作（$thisMonthCount 次），和上个月一样。"
        }
    }

    // 便捷封装：直接从发作列表 + today 计算本月/上月计数并出文案。
    fun monthlyReviewText(
        episodes: List<AnxietyEpisode>,
        today: LocalDate,
        zone: ZoneId
    ): String? {
        val thisMonth = episodeCountInMonth(episodes, today.year, today.monthValue, zone)
        val prev = today.minusMonths(1)
        val lastMonth = episodeCountInMonth(episodes, prev.year, prev.monthValue, zone)
        return monthlyReviewText(thisMonth, lastMonth)
    }
}
