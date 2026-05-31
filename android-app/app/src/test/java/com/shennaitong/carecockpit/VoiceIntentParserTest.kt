package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.voice.VoiceIntentParser
import com.shennaitong.carecockpit.domain.voice.VoiceRecordType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// A3 语音意图解析单测（契约 WS-4.2，R11）。
// **这组断言是双端共享规格**：iOS VoiceIntentParser 测试必须逐条对齐同样的输入→类型映射（R9）。
// 纯 JVM 逻辑测试，无平台依赖。
class VoiceIntentParserTest {

    // 各类型的代表性口语句子应路由到正确记录类型。
    @Test
    fun testEpisodeKeywords() {
        assertEquals(VoiceRecordType.EPISODE, VoiceIntentParser.parse("刚才突然惊恐发作，心慌得厉害").type)
        assertEquals(VoiceRecordType.EPISODE, VoiceIntentParser.parse("有点焦虑，喘不过气").type)
    }

    @Test
    fun testMedicationKeywords() {
        assertEquals(VoiceRecordType.MEDICATION, VoiceIntentParser.parse("刚吃药了，半片劳拉").type)
        assertEquals(VoiceRecordType.MEDICATION, VoiceIntentParser.parse("吃了一颗舍曲林").type)
    }

    @Test
    fun testSleepKeywords() {
        assertEquals(VoiceRecordType.SLEEP, VoiceIntentParser.parse("昨晚失眠，三点才入睡").type)
        assertEquals(VoiceRecordType.SLEEP, VoiceIntentParser.parse("中午补了个午睡").type)
    }

    @Test
    fun testCheckInKeywords() {
        assertEquals(VoiceRecordType.CHECK_IN, VoiceIntentParser.parse("记一下今日状态，精力还行").type)
    }

    @Test
    fun testFrictionKeywords() {
        assertEquals(VoiceRecordType.FRICTION, VoiceIntentParser.parse("一直拖延，看不进去书").type)
        assertEquals(VoiceRecordType.FRICTION, VoiceIntentParser.parse("学习启动困难，动不了").type)
    }

    // 英文/混合关键词（大小写无关）。
    @Test
    fun testCaseInsensitiveEnglish() {
        assertEquals(VoiceRecordType.EPISODE, VoiceIntentParser.parse("sudden PANIC attack").type)
        assertEquals(VoiceRecordType.MEDICATION, VoiceIntentParser.parse("took 5 MG").type)
    }

    // 空/纯空白 → UNKNOWN，不猜。
    @Test
    fun testBlankIsUnknown() {
        assertEquals(VoiceRecordType.UNKNOWN, VoiceIntentParser.parse("").type)
        assertEquals(VoiceRecordType.UNKNOWN, VoiceIntentParser.parse("   ").type)
    }

    // 无任何关键词命中 → UNKNOWN（交用户在预览页手选）。
    @Test
    fun testNoKeywordIsUnknown() {
        assertEquals(VoiceRecordType.UNKNOWN, VoiceIntentParser.parse("今天天气不错出去走了走").type)
    }

    // 多类型并列最高分 → UNKNOWN（歧义不替用户猜）。
    @Test
    fun testTieBreaksToUnknown() {
        // 「心悸」(episode) 与「做梦」(sleep) 各命中一次，平局 → UNKNOWN。
        val result = VoiceIntentParser.parse("心悸还做梦")
        assertEquals(VoiceRecordType.UNKNOWN, result.type)
        assertEquals(1, result.scores[VoiceRecordType.EPISODE])
        assertEquals(1, result.scores[VoiceRecordType.SLEEP])
    }

    // 唯一最高分采纳（某类多词命中胜出）。
    @Test
    fun testHighestScoreWins() {
        // 「失眠」「入睡」两词命中 sleep，「焦虑」一词命中 episode → sleep 胜。
        val result = VoiceIntentParser.parse("焦虑导致失眠，很久才入睡")
        assertEquals(VoiceRecordType.SLEEP, result.type)
        assertTrue((result.scores[VoiceRecordType.SLEEP] ?: 0) > (result.scores[VoiceRecordType.EPISODE] ?: 0))
    }

    // draft() 透传 transcript（去空白）与置信度，初始未确认。
    @Test
    fun testDraftCarriesFields() {
        val draft = VoiceIntentParser.draft("  昨晚失眠  ", confidence = 0.87f)
        assertEquals("昨晚失眠", draft.transcript)
        assertEquals(VoiceRecordType.SLEEP, draft.targetType)
        assertEquals(0.87f, draft.confidence)
        assertEquals(false, draft.isConfirmed)
    }

    // confirmed() 置确认标志，不改其它字段。
    @Test
    fun testConfirmedFlag() {
        val draft = VoiceIntentParser.draft("吃药了").confirmed()
        assertTrue(draft.isConfirmed)
        assertEquals(VoiceRecordType.MEDICATION, draft.targetType)
    }
}
