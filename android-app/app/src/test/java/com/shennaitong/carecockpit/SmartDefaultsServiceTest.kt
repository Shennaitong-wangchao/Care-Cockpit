package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.smartdefaults.SmartDefaultsService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * A6 智能默认值纯逻辑单测（契约 WS-4.5 / R11）。
 * 与 iOS SmartDefaultsServiceTests 对拍：同输入断言同输出，守 R9 双端对齐。
 * 固定时区 UTC + 固定 Instant，保证确定性。
 */
class SmartDefaultsServiceTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    // 造指定 UTC 小时的 Instant（固定参考日 2026-05-31）。
    private fun date(hour: Int): Instant =
        Instant.parse("2026-05-31T00:00:00Z").plusSeconds(hour * 3600L)

    // ---- timeOfDay 分段 ----
    @Test
    fun `timeOfDay分段对齐iOS`() {
        assertEquals(SmartDefaultsService.TimeOfDay.EARLY_MORNING, SmartDefaultsService.timeOfDay(date(2), zone))
        assertEquals(SmartDefaultsService.TimeOfDay.MORNING, SmartDefaultsService.timeOfDay(date(8), zone))
        assertEquals(SmartDefaultsService.TimeOfDay.AFTERNOON, SmartDefaultsService.timeOfDay(date(14), zone))
        assertEquals(SmartDefaultsService.TimeOfDay.EVENING, SmartDefaultsService.timeOfDay(date(20), zone))
        assertEquals(SmartDefaultsService.TimeOfDay.NIGHT, SmartDefaultsService.timeOfDay(date(23), zone))
    }

    // ---- mostFrequent 众数 ----
    @Test
    fun `mostFrequent取众数`() {
        assertEquals("a", SmartDefaultsService.mostFrequent(listOf("a", "b", "a", "c")))
    }

    @Test
    fun `mostFrequent空输入返回null`() {
        assertNull(SmartDefaultsService.mostFrequent(emptyList<String>()))
    }

    @Test
    fun `mostFrequent并列取更近一条`() {
        // 数组按时间降序传入（首个最近）。a 与 b 各 1 次，应取更近的 a。
        assertEquals("a", SmartDefaultsService.mostFrequent(listOf("a", "b")))
    }

    @Test
    fun `mostFrequent只看窗口内`() {
        // 窗口 5：前 5 个全是 x，超窗口的 y 不计入。
        val values = List(5) { "x" } + List(10) { "y" }
        assertEquals("x", SmartDefaultsService.mostFrequent(values))
    }

    // ---- 用药默认值 ----
    @Test
    fun `medication取最近药名剂量下午时段取上次原因`() {
        val recent = listOf(
            MedicationLog(medicineName = "舍曲林", doseText = "1片", reason = "医生安排"),
            MedicationLog(medicineName = "劳拉", doseText = "0.5片", reason = "焦虑发作")
        )
        val d = SmartDefaultsService.medicationDefaults(recent, now = date(14), zone = zone)
        assertEquals("舍曲林", d.medicineName)
        assertEquals("1片", d.doseText)
        assertEquals("医生安排", d.reason)
    }

    @Test
    fun `medication深夜时段原因默认睡前`() {
        val recent = listOf(MedicationLog(medicineName = "舍曲林", doseText = "1片", reason = "焦虑发作"))
        val d = SmartDefaultsService.medicationDefaults(recent, now = date(22), zone = zone)
        assertEquals("睡前", d.reason)
    }

    @Test
    fun `medication空历史回退`() {
        val d = SmartDefaultsService.medicationDefaults(emptyList(), now = date(14), zone = zone)
        assertEquals("", d.medicineName)
        assertEquals("按医嘱", d.doseText)
        assertEquals("医生安排", d.reason)
    }

    // ---- 睡眠类型默认值 ----
    @Test
    fun `sleepType白天默认午睡`() {
        assertEquals("午睡", SmartDefaultsService.sleepTypeDefault(date(14), zone))
    }

    @Test
    fun `sleepType夜间默认夜间睡眠`() {
        assertEquals("夜间睡眠", SmartDefaultsService.sleepTypeDefault(date(23), zone))
        assertEquals("夜间睡眠", SmartDefaultsService.sleepTypeDefault(date(2), zone))
    }

    // ---- 每日状态默认值 ----
    @Test
    fun `checkIn取最近均值`() {
        val recent = listOf(
            DailyCheckIn(moodScore = 6, anxietyScore = 4, energyScore = 6, sleepHours = 7.0, sleepQuality = 6, startupDifficulty = 4),
            DailyCheckIn(moodScore = 4, anxietyScore = 6, energyScore = 4, sleepHours = 8.0, sleepQuality = 4, startupDifficulty = 6)
        )
        val d = SmartDefaultsService.checkInDefaults(recent)
        assertEquals(5, d.moodScore)
        assertEquals(5, d.anxietyScore)
        assertEquals(5, d.energyScore)
        assertEquals(7.5, d.sleepHours, 0.001)
        assertEquals(5, d.sleepQuality)
        assertEquals(5, d.startupDifficulty)
    }

    @Test
    fun `checkIn空历史中性默认`() {
        val d = SmartDefaultsService.checkInDefaults(emptyList())
        assertEquals(SmartDefaultsService.CheckInDefaults(5, 5, 5, 7.0, 5, 5), d)
    }

    @Test
    fun `checkIn只取窗口内均值`() {
        // 窗口外极端值不应拉偏：前 5 条均为 5，后面 10 条均为 0。
        val window = List(5) { DailyCheckIn(moodScore = 5, anxietyScore = 5, energyScore = 5, sleepHours = 7.0, sleepQuality = 5, startupDifficulty = 5) }
        val old = List(10) { DailyCheckIn(moodScore = 0, anxietyScore = 0, energyScore = 0, sleepHours = 0.0, sleepQuality = 0, startupDifficulty = 0) }
        val d = SmartDefaultsService.checkInDefaults(window + old)
        assertEquals(5, d.moodScore)
        assertEquals(7.0, d.sleepHours, 0.001)
    }

    // ---- 启动困难最小下一步默认值 ----
    @Test
    fun `minimumNextStep取最常用`() {
        val recent = listOf(
            StudyFrictionLog(minimumNextStep = "只写标题"),
            StudyFrictionLog(minimumNextStep = "只写标题"),
            StudyFrictionLog(minimumNextStep = "只打开书")
        )
        assertEquals("只写标题", SmartDefaultsService.minimumNextStepDefault(recent))
    }

    @Test
    fun `minimumNextStep空历史回退`() {
        assertEquals("只打开书", SmartDefaultsService.minimumNextStepDefault(emptyList()))
    }
}
