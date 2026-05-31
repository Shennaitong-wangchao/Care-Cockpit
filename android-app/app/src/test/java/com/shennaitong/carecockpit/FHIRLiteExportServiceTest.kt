package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.data.backup.FHIRLiteExportService
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.SleepSession
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// C6 FHIR-lite 结构有效性测试。验证 Bundle/Observation 资源类型、必填字段、标注存在，且空数据不崩。
class FHIRLiteExportServiceTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun parse(text: String) = json.parseToJsonElement(text).jsonObject

    @Test
    fun `Bundle结构有效且类型正确`() {
        val text = FHIRLiteExportService.export(
            checkIns = listOf(DailyCheckIn(moodScore = 6, anxietyScore = 4, energyScore = 5, sleepHours = 7.5)),
            episodes = listOf(AnxietyEpisode(intensity = 8)),
            sleepSessions = emptyList(),
            now = Instant.parse("2026-05-31T00:00:00Z")
        )
        val bundle = parse(text)
        assertEquals("Bundle", bundle["resourceType"]?.jsonPrimitive?.content)
        assertEquals("collection", bundle["type"]?.jsonPrimitive?.content)
        assertNotNull("Bundle 必须含 timestamp", bundle["timestamp"])
        // 标注：非正式医疗数据交换。
        assertTrue(bundle.toString().contains("not a formal medical data exchange"))

        val entries = bundle["entry"]?.jsonArray ?: error("缺少 entry")
        // 每日状态产出 4 条 Observation + 1 条发作强度 = 5 条。
        assertEquals(5, entries.size)
    }

    @Test
    fun `每条资源都是合法Observation且含必填字段`() {
        val text = FHIRLiteExportService.export(
            checkIns = listOf(DailyCheckIn()),
            episodes = emptyList(),
            sleepSessions = emptyList()
        )
        val entries = parse(text)["entry"]!!.jsonArray
        for (entry in entries) {
            val res = entry.jsonObject["resource"]!!.jsonObject
            assertEquals("Observation", res["resourceType"]?.jsonPrimitive?.content)
            assertEquals("final", res["status"]?.jsonPrimitive?.content)
            assertNotNull("Observation 必须含 id", res["id"])
            assertNotNull("Observation 必须含 code", res["code"])
            assertNotNull("Observation 必须含 effectiveDateTime", res["effectiveDateTime"])
        }
    }

    @Test
    fun `睡眠会话映射为睡眠时长Observation使用LOINC`() {
        val text = FHIRLiteExportService.export(
            checkIns = emptyList(),
            episodes = emptyList(),
            sleepSessions = listOf(
                SleepSession(
                    startTime = Instant.parse("2026-05-30T23:00:00Z"),
                    endTime = Instant.parse("2026-05-31T07:00:00Z")
                )
            )
        )
        // LOINC 93832-4 = Sleep duration。
        assertTrue(text.contains("93832-4"))
        assertTrue(text.contains("loinc.org"))
    }

    @Test
    fun `无时长睡眠会话被跳过`() {
        val text = FHIRLiteExportService.export(
            checkIns = emptyList(),
            episodes = emptyList(),
            sleepSessions = listOf(SleepSession(endTime = null, durationMinutes = null))
        )
        val entries = parse(text)["entry"]!!.jsonArray
        assertTrue("无时长的睡眠不应产出 Observation", entries.isEmpty())
    }

    @Test
    fun `全空数据不崩仍产出合法空Bundle`() {
        val text = FHIRLiteExportService.export(emptyList(), emptyList(), emptyList())
        val bundle = parse(text)
        assertEquals("Bundle", bundle["resourceType"]?.jsonPrimitive?.content)
        assertEquals(0, bundle["entry"]?.jsonArray?.size ?: -1)
    }
}
