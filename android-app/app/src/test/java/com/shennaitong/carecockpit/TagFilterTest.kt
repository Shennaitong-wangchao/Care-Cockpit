package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.ui.insights.TagFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B6 标签筛选纯逻辑单测（契约 §B6：自由文本、OR 语义、空选不过滤）。
 */
class TagFilterTest {

    @Test
    fun `collectAllTags去空白去重并字典序`() {
        val checkIns = listOf(DailyCheckIn(tags = listOf(" 考试周 ", "复诊前")))
        val episodes = listOf(AnxietyEpisode(tags = listOf("考试周", "")))
        val meds = listOf(MedicationLog(tags = listOf("换药")))
        val tags = TagFilter.collectAllTags(checkIns, episodes, meds)
        assertEquals(listOf("复诊前", "换药", "考试周"), tags)
    }

    @Test
    fun `空选时matches恒为真`() {
        assertTrue(TagFilter.matches(listOf("考试周"), emptySet()))
        assertTrue(TagFilter.matches(emptyList(), emptySet()))
    }

    @Test
    fun `matches为OR语义任一命中即保留`() {
        assertTrue(TagFilter.matches(listOf("考试周", "失眠"), setOf("失眠", "其它")))
        assertFalse(TagFilter.matches(listOf("考试周"), setOf("失眠")))
    }

    @Test
    fun `filterEpisodes按选中标签过滤`() {
        val a = AnxietyEpisode(tags = listOf("考试周"))
        val b = AnxietyEpisode(tags = listOf("复诊前"))
        val c = AnxietyEpisode(tags = emptyList())
        val filtered = TagFilter.filterEpisodes(listOf(a, b, c), setOf("考试周"))
        assertEquals(listOf(a), filtered)
    }
}
