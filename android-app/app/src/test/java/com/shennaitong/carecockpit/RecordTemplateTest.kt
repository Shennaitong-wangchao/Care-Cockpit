package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RecordTemplateKind
import com.shennaitong.carecockpit.domain.model.RecordTemplatePayload
import com.shennaitong.carecockpit.domain.model.RecordTemplatePayloadCoding
import com.shennaitong.carecockpit.domain.smartdefaults.RecordTemplateService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A8 模板纯逻辑 + 负载编解码单测（契约 WS-4.5 / R11）。
 * 与 iOS RecordTemplate / RecordTemplateService 对拍（R9）：负载抽取、空值归一、编解码往返、脏值兜底。
 */
class RecordTemplateTest {

    @Test
    fun `从用药记录抽负载保留药名剂量原因`() {
        val log = MedicationLog(medicineName = "劳拉西泮", doseText = "1片", reason = "焦虑发作", sideEffects = listOf("困倦"))
        val p = RecordTemplateService.payload(from = log)
        assertEquals("劳拉西泮", p.medicineName)
        assertEquals("1片", p.doseText)
        assertEquals("焦虑发作", p.reason)
        assertEquals(listOf("困倦"), p.sideEffects)
    }

    @Test
    fun `从发作记录抽负载空备注归一为null`() {
        val episode = AnxietyEpisode(intensity = 7, symptoms = listOf("心慌"), triggers = listOf("学习"), note = "")
        val p = RecordTemplateService.payload(from = episode)
        assertEquals(7, p.intensity)
        assertEquals(listOf("心慌"), p.symptoms)
        assertEquals(listOf("学习"), p.triggers)
        // 空备注/空标签归一为 null，避免「带出」时清空用户输入。
        assertNull(p.note)
        assertNull(p.tags)
    }

    @Test
    fun `makeTemplate名字为空回退kind展示名`() {
        val t = RecordTemplateService.makeTemplate("   ", RecordTemplateKind.MEDICATION, RecordTemplatePayload())
        assertEquals("用药记录", t.name)
        assertEquals(RecordTemplateKind.MEDICATION, t.kind)
    }

    @Test
    fun `makeTemplate去空白保留名字`() {
        val t = RecordTemplateService.makeTemplate("  晚间安定 ", RecordTemplateKind.MEDICATION, RecordTemplatePayload())
        assertEquals("晚间安定", t.name)
    }

    @Test
    fun `负载JSON编解码往返一致`() {
        val original = RecordTemplatePayload(
            medicineName = "舍曲林",
            doseText = "1片",
            intensity = 6,
            symptoms = listOf("心慌", "手抖"),
            note = "考试前"
        )
        val encoded = RecordTemplatePayloadCoding.encode(original)
        val decoded = RecordTemplatePayloadCoding.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `负载解码空串回退空负载`() {
        assertEquals(RecordTemplatePayload(), RecordTemplatePayloadCoding.decode(""))
        assertEquals(RecordTemplatePayload(), RecordTemplatePayloadCoding.decode(null))
    }

    @Test
    fun `负载解码脏数据回退空负载不崩`() {
        assertEquals(RecordTemplatePayload(), RecordTemplatePayloadCoding.decode("{不是合法json"))
    }

    @Test
    fun `kind解码未知值回退medication`() {
        assertEquals(RecordTemplateKind.MEDICATION, RecordTemplateKind.decode("unknown"))
        assertEquals(RecordTemplateKind.MEDICATION, RecordTemplateKind.decode(null))
        assertEquals(RecordTemplateKind.ANXIETY_EPISODE, RecordTemplateKind.decode("anxietyEpisode"))
    }
}
