package com.shennaitong.carecockpit.ui.insights

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog

// B6 标签自由探索的纯逻辑：收集全部已用标签 + 按选中标签筛选记录。
// 标签是用户自由文本，不预设语义（契约 §B6）。筛选语义：OR（任一命中即保留），空选 = 不过滤。
object TagFilter {

    // 汇总三类带 tags 字段的记录里出现过的全部标签，去空白、去重、按字典序排序（稳定 UI）。
    fun collectAllTags(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>
    ): List<String> {
        val set = LinkedHashSet<String>()
        checkIns.forEach { addTags(set, it.tags) }
        episodes.forEach { addTags(set, it.tags) }
        medications.forEach { addTags(set, it.tags) }
        return set.sorted()
    }

    private fun addTags(into: MutableSet<String>, tags: List<String>) {
        tags.forEach { raw ->
            val t = raw.trim()
            if (t.isNotEmpty()) into.add(t)
        }
    }

    // 判断一条记录的 tags 是否命中选中集合（OR）。selected 为空表示不过滤，恒返回 true。
    fun matches(recordTags: List<String>, selected: Set<String>): Boolean {
        if (selected.isEmpty()) return true
        val normalized = recordTags.map { it.trim() }
        return selected.any { normalized.contains(it) }
    }

    fun filterCheckIns(items: List<DailyCheckIn>, selected: Set<String>): List<DailyCheckIn> =
        items.filter { matches(it.tags, selected) }

    fun filterEpisodes(items: List<AnxietyEpisode>, selected: Set<String>): List<AnxietyEpisode> =
        items.filter { matches(it.tags, selected) }

    fun filterMedications(items: List<MedicationLog>, selected: Set<String>): List<MedicationLog> =
        items.filter { matches(it.tags, selected) }
}
