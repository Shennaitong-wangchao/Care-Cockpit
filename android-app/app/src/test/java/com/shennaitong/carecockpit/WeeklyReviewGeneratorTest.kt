package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.WeeklyReviewGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// 迁移自 iOS CareCockpitTests/WeeklyReviewGeneratorTests.swift。
// 被测：WeeklyReviewGenerator.generate / generateMarkdown，验证 recordDays、topTriggers 与 markdown 片段。
class WeeklyReviewGeneratorTest {

    // 对应 iOS Date(timeIntervalSince1970: 1_700_000_000)。
    private val now: Instant = Instant.ofEpochSecond(1_700_000_000)

    @Test
    fun testEmptyDataWeeklyReview() {
        val review = WeeklyReviewGenerator.generate(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            now = now
        )

        assertTrue(review.markdown.contains("# Care Cockpit 周回顾"))
        assertTrue(review.markdown.contains("本周记录天数：0 天"))
        assertTrue(review.markdown.contains("暂无睡眠记录"))
    }

    @Test
    fun testWeeklyReviewWithDataContainsKeyOverview() {
        val review = WeeklyReviewGenerator.generate(
            episodes = listOf(
                AnxietyEpisode(
                    startTime = now,
                    intensity = 8,
                    triggers = listOf("学习"),
                    copingActions = listOf("喝水")
                )
            ),
            medications = emptyList(),
            checkIns = listOf(
                DailyCheckIn(
                    date = now,
                    energyScore = 3,
                    sleepHours = 6.0,
                    startupDifficulty = 7
                )
            ),
            frictions = listOf(
                StudyFrictionLog(
                    time = now,
                    plannedTask = "数学",
                    frictionTypes = listOf("任务太大")
                )
            ),
            now = now
        )

        assertTrue(review.markdown.contains("焦虑高峰"))
        assertTrue(review.markdown.contains("精力低谷"))
        assertTrue(review.markdown.contains("启动困难概况"))
        assertTrue(review.markdown.contains("下周可以继续观察"))
    }

    @Test
    fun testWeeklyReviewTopFactorsAreCorrect() {
        val review = WeeklyReviewGenerator.generate(
            episodes = listOf(
                AnxietyEpisode(startTime = now, triggers = listOf("学习"), copingActions = listOf("喝水")),
                AnxietyEpisode(
                    startTime = now.minusSeconds(1_000),
                    triggers = listOf("学习"),
                    copingActions = listOf("找家人")
                ),
                AnxietyEpisode(
                    startTime = now.minusSeconds(2_000),
                    triggers = listOf("睡眠不足"),
                    copingActions = listOf("喝水")
                )
            ),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = listOf(
                StudyFrictionLog(time = now, frictionTypes = listOf("身体困")),
                StudyFrictionLog(time = now, frictionTypes = listOf("身体困", "任务太大"))
            ),
            now = now
        )

        assertEquals("学习", review.topTriggers.first().first)
        assertEquals(2, review.topTriggers.first().second)
        assertEquals("喝水", review.topCopingActions.first().first)
        assertEquals("身体困", review.topFrictionTypes.first().first)
    }

    @Test
    fun testWeeklyReviewDoesNotContainShamingCopyOrForbiddenPhrases() {
        val markdown = WeeklyReviewGenerator.generateMarkdown(
            episodes = emptyList(),
            medications = emptyList(),
            checkIns = emptyList(),
            frictions = emptyList(),
            now = now
        )

        assertFalse(markdown.contains("表现不好"))
        assertFalse(markdown.contains("你差劲"))
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(markdown))
    }
}
