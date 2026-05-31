package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.platform.voice.NoopVoiceTranscriber
import com.shennaitong.carecockpit.platform.voice.VoiceTranscriber
import com.shennaitong.carecockpit.platform.voice.VoiceTranscriptionError
import com.shennaitong.carecockpit.platform.voice.VoiceTranscriptionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// A3 语音转写降级实现单测（契约 WS-4.2，R12）。
// 验证 NoopVoiceTranscriber 在「无语音能力」场景下的契约行为：不可用、start 立即回调 unavailable、
// stop/cancel 无副作用且全程不抛异常。与 iOS NoopVoiceTranscriber 测试逐条对齐（R9）。
// 纯 JVM 单测，无平台依赖（fake/noop 注入即可）。
class NoopVoiceTranscriberTest {

    private val transcriber: VoiceTranscriber = NoopVoiceTranscriber()

    // 降级实现永远报告不可用 → UI 隐藏/置灰语音入口。
    @Test
    fun testIsAvailableReturnsFalse() {
        assertFalse(transcriber.isAvailable())
    }

    // start 立即以 unavailable 失败，不抛异常（守 R12）。
    @Test
    fun testStartEmitsUnavailableError() {
        val events = mutableListOf<VoiceTranscriptionEvent>()
        transcriber.start { events.add(it) }
        assertEquals(1, events.size)
        val event = events.first()
        assertTrue(event is VoiceTranscriptionEvent.Error)
        assertEquals(
            VoiceTranscriptionError.unavailable,
            (event as VoiceTranscriptionEvent.Error).reason
        )
    }

    // stop / cancel 在无会话时安全空操作，不抛异常、不投递额外事件。
    @Test
    fun testStopAndCancelAreSafeNoops() {
        transcriber.stop()
        transcriber.cancel()
        // 走到这里即说明未抛异常。
        assertTrue(true)
    }

    // 多次 start 都应稳定回调 unavailable，幂等无副作用。
    @Test
    fun testRepeatedStartIsIdempotent() {
        repeat(3) {
            var got: VoiceTranscriptionEvent? = null
            transcriber.start { got = it }
            assertTrue(got is VoiceTranscriptionEvent.Error)
        }
    }
}
