package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.data.backup.BackupMappers
import com.shennaitong.carecockpit.data.backup.SleepSessionBackupDTO
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.validation.SleepSessionValidator
import com.shennaitong.carecockpit.domain.validation.hasErrors
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// 迁移自 iOS SleepSessionTests.swift，逐条保留每个 test 验证的行为与期望。
// 被测：SleepSessionValidator、domain SleepSession 的 effectiveDurationMinutes 计算与构造约束、
// 以及 SleepSessionBackupDTO 的编解码（plain JUnit4，无需 Robolectric）。
class SleepSessionTest {

    // 编解码用的 Json 实例，DTO 字段已通过注解配置序列化器，默认配置即可往返。
    private val json = Json

    // 合法数据（90 分钟午睡）经校验不应产生错误
    @Test
    fun testSleepSessionValidatorAcceptsValidData() {
        val start = Instant.now()
        val end = start.plusSeconds(90 * 60)

        val messages = SleepSessionValidator.validate(
            startTime = start,
            endTime = end,
            durationMinutes = 90,
            sleepQuality = 7,
            wakeEnergy = 6,
            wakeMood = 6,
            note = "午睡后清醒"
        )

        assertFalse(messages.hasErrors)
    }

    // 结束时间早于开始时间时应返回错误，文案命中“结束时间不能比开始时间早”
    @Test
    fun testSleepSessionValidatorRejectsEndBeforeStart() {
        val start = Instant.now()
        val end = start.minusSeconds(60)

        val messages = SleepSessionValidator.validate(
            startTime = start,
            endTime = end,
            durationMinutes = null,
            sleepQuality = 5,
            wakeEnergy = 5,
            wakeMood = 5,
            note = ""
        )

        assertTrue(messages.hasErrors)
        assertTrue(messages.any { it.text.contains("结束时间不能比开始时间早") })
    }

    // 备份 DTO 编解码：endTime 存在时时长由 effectiveDurationMinutes 实时计算（120 分钟），其余字段往返一致
    @Test
    fun testSleepSessionDTOEncodeDecode() {
        // 对应 iOS：构造 domain SleepSession 后用 SleepSessionBackupDTO(session) 转 DTO。
        // 两个时间戳相差 7200 秒 = 120 分钟，endTime 存在故 durationMinutes 由计算属性给出。
        val session = SleepSession(
            startTime = Instant.ofEpochSecond(1_700_000_000),
            endTime = Instant.ofEpochSecond(1_700_007_200),
            sleepType = "药后睡眠",
            sleepQuality = 6,
            wakeEnergy = 4,
            wakeMood = 5,
            preSleepState = listOf("药后困"),
            afterWakeState = listOf("仍然困"),
            relatedMedication = true,
            note = "记录事实"
        )

        val dto = BackupMappers.toDTO(session)
        val data = json.encodeToString(SleepSessionBackupDTO.serializer(), dto)
        val decoded = json.decodeFromString(SleepSessionBackupDTO.serializer(), data)

        assertEquals("药后睡眠", decoded.sleepType)
        assertEquals(120, decoded.durationMinutes)
        assertEquals(listOf("药后困"), decoded.preSleepState)
        assertTrue(decoded.relatedMedication)
    }
}
