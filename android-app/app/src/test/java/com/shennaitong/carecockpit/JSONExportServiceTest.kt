package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.data.backup.JSONExportService
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 迁移自 iOS CareCockpitTests/JSONExportServiceTests.swift。
// 验证 data.backup.JSONExportService.export 产出的明文导出 JSON：非空、可解析、
// 含约定的顶层键/值（appName、各记录数组）以及隐私声明。
// 纯 JVM 单测：用 kotlinx.serialization 解析 JSON，不依赖 Robolectric/org.json。
class JSONExportServiceTest {

    // 复用被测服务相同的解析器（仅用于读取导出结果，配置不影响解析正确性）。
    private val json = Json

    // 对应 iOS try XCTUnwrap(object as? [String: Any])：把导出字符串解析成顶层 JSON 对象。
    private fun parseObject(text: String): JsonObject =
        json.parseToJsonElement(text).jsonObject

    // 对应 iOS testExportNonEmptyJSON。
    @Test
    fun testExportNonEmptyJSON() {
        val jsonText = JSONExportService.export(
            checkIns = listOf(DailyCheckIn(anxietyScore = 6)),
            episodes = listOf(AnxietyEpisode(intensity = 7, symptoms = listOf("心慌"))),
            medications = listOf(MedicationLog(medicineName = "按医嘱药物", doseText = "按医嘱")),
            frictions = listOf(StudyFrictionLog(subject = "数学", plannedTask = "只做一道题")),
            sleepSessions = listOf(SleepSession(sleepType = "午睡")),
            settings = AppSettings(hasAcceptedDisclaimer = true)
        )

        // 对应 XCTAssertFalse(json.isEmpty)。
        assertFalse(jsonText.isEmpty())

        val dictionary = parseObject(jsonText)

        // 对应 XCTAssertEqual(dictionary["appName"], "Care Cockpit")。
        assertEquals("Care Cockpit", dictionary["appName"]?.jsonPrimitive?.content)

        // 对应 XCTAssertNotNil(dictionary[...])：各记录数组顶层键存在且非 JSON null。
        for (key in listOf(
            "dailyCheckIns",
            "anxietyEpisodes",
            "medicationLogs",
            "studyFrictionLogs",
            "sleepSessions"
        )) {
            assertTrue("缺少顶层键 $key", dictionary.containsKey(key))
            assertNotNull("$key 不应为 null", dictionary[key])
            assertFalse("$key 不应为 JSON null", dictionary[key] is JsonNull)
        }

        // 任务要求：断言导出 JSON 含隐私声明（iOS 端 AppConstants.PRIVACY_NOTE）。
        assertEquals(AppConstants.PRIVACY_NOTE, dictionary["privacyNote"]?.jsonPrimitive?.content)
    }

    // 对应 iOS testExportEmptyDataDoesNotCrash：全空数据 + settings 为 null 不崩溃，仍产出可解析 JSON。
    // sleepSessions 走默认空列表（与 iOS 调用省略该参数等价）。
    @Test
    fun testExportEmptyDataDoesNotCrash() {
        val jsonText = JSONExportService.export(
            checkIns = emptyList(),
            episodes = emptyList(),
            medications = emptyList(),
            frictions = emptyList(),
            settings = null
        )

        // 对应 XCTAssertNotNil(object)：能解析出顶层对象即视为成功。
        val obj = parseObject(jsonText)
        assertNotNull(obj)
    }
}
