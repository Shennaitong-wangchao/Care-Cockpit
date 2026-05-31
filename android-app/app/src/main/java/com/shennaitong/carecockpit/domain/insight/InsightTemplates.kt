package com.shennaitong.carecockpit.domain.insight

// Wave 2 洞察文案模板表（对应 docs/INSIGHT_TEMPLATES.md，双端共用单一事实源）。
// 铁律：B 桶所有展示文字只能来自本表，引擎只填占位（{key}），绝不自由造句（R5）。
// 每条模板已过 MASTER_ROADMAP §6.3 审校：无诊断 / 无用药增减暗示 / 无因果词(R6) / 含转介出口(R7) / 评分不驱动行为(R8)。
// 改文案只改本表，两端同步。en 为 Wave 5 双语预留，本期主渲染走 zh。
object InsightTemplates {

    // 一条模板的多语言文案。占位符用 {key}，与 InsightCard.params 的键一一对应。
    data class Template(val zh: String, val en: String)

    // templateId -> 模板。键与 INSIGHT_SPEC.md 的规则产出 templateId 完全一致。
    val templates: Map<String, Template> = mapOf(
        // cooccurrence.sleep_anxiety（共现，最高合规风险）：只说「常出现在相近的日子」，不连因果，含转介出口。
        "cooccurrence.sleep_anxiety" to Template(
            zh = "你的发作记录和睡眠较短的夜晚，常出现在相近的日子里（{nights} 次）。是否相关，可以和医生聊聊。",
            en = "Your episode notes and shorter-sleep nights have shown up around the same days ({nights} times). Whether they're related is worth talking over with your doctor."
        ),
        // baseline.calmer_week（基线偏离·更安静）：纯描述偏离，无「变好/继续保持」类指令。
        "baseline.calmer_week" to Template(
            zh = "这一周你记录的发作次数（{n} 次），比你近 30 天的平时要少一些。",
            en = "This week you logged fewer episodes ({n}) than your usual over the past 30 days."
        ),
        // baseline.busier_week（基线偏离·更吵）：不说「恶化/该就医」，用「如果需要…可以聊聊」软转介。
        "baseline.busier_week" to Template(
            zh = "这一周你记录的发作次数（{n} 次），比你近 30 天的平时要多一些。如果需要，可以和医生聊聊最近的状态。",
            en = "This week you logged more episodes ({n}) than your usual over the past 30 days. If it helps, you can share how you've been with your doctor."
        ),
        // descriptive.weekly_summary（描述性周览）：纯计数，末句强调「只是汇总」防止被读成结论。
        "descriptive.weekly_summary" to Template(
            zh = "本周：发作 {n} 次，平均每天睡眠约 {h} 小时，用药记录 {m} 次。这只是你记录的汇总。",
            en = "This week: {n} episodes, about {h} hours of sleep a day on average, {m} medication entries. Just a summary of what you logged."
        ),
        // descriptive.streak（连续记录里程碑·非评判）：鼓励记录行为本身，不评价健康状况。
        "descriptive.streak" to Template(
            zh = "你已经连续记录 {days} 天了。记录这件事本身就不容易，谢谢你坚持照顾自己。",
            en = "You've logged {days} days in a row. Keeping a record isn't easy — thank you for looking after yourself."
        )
    )

    // 禁词表（R6，随测试扫描；命中任一即合规测试失败）。
    // 软措辞「如果需要 / 是否相关 / 可以和医生聊聊」是允许的转介语言，不在禁词内（见 INSIGHT_TEMPLATES.md 例外说明）。
    val bannedPhrases: List<String> = listOf(
        "因为", "所以", "导致", "引发", "会引起", "造成", "使得", "因此",
        "说明你", "意味着你", "表明你", "证明", "由于",
        // 英文对应（大小写不敏感比较，见 containsBannedPhrase）。
        "because", "therefore", "causes", "leads to", "results in", "due to", "proves that", "means you"
    )

    // 渲染契约：按 card.templateId 取本表对应语言条目，用 card.params 做 {key} 字符串替换。
    // 找不到模板 -> 返回 null（展示层据此不显示该卡，绝不显示 raw templateId 或半渲染文本）。
    // useChinese=true 走 zh（本期主文案），false 走 en（双语预留）。
    fun render(card: InsightCard, useChinese: Boolean = true): String? {
        val template = templates[card.templateId] ?: return null
        val raw = if (useChinese) template.zh else template.en
        return applyParams(raw, card.params)
    }

    // {key} 占位替换。缺失的 key 原样保留 {key}（不静默吞掉，便于测试发现漏填）。
    private fun applyParams(text: String, params: Map<String, String>): String {
        var result = text
        for ((key, value) in params) {
            result = result.replace("{$key}", value)
        }
        return result
    }

    // 合规自检：判断一段渲染输出是否命中禁词（英文忽略大小写）。供测试与展示层兜底使用。
    fun containsBannedPhrase(text: String): Boolean {
        val lower = text.lowercase()
        return bannedPhrases.any { phrase ->
            val p = phrase.lowercase()
            lower.contains(p)
        }
    }
}
