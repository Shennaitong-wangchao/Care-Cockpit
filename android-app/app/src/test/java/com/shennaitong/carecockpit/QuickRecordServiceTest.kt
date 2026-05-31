package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.domain.smartdefaults.QuickRecordService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A7 一键最小记录单测（契约 WS-4.5 / R11）。
 * 与 iOS QuickRecordServiceTests 对拍（R9）：最小记录的占位值 + 全部能过各自 Validator（无 error）。
 */
class QuickRecordServiceTest {

    @Test
    fun `最小发作记录强度中性无结束时间`() {
        val e = QuickRecordService.makeMinimalAnxietyEpisode()
        assertEquals(5, e.intensity)
        assertNull(e.endTime)
        assertTrue(e.symptoms.isEmpty())
    }

    @Test
    fun `最小用药记录用可识别占位`() {
        val m = QuickRecordService.makeMinimalMedicationLog()
        assertEquals("按医嘱药物", m.medicineName)
        assertEquals("按医嘱", m.doseText)
        assertEquals("医生安排", m.reason)
    }

    @Test
    fun `最小睡眠记录无结束无时长`() {
        val s = QuickRecordService.makeMinimalSleepSession()
        assertNull(s.endTime)
        assertNull(s.durationMinutes)
    }

    @Test
    fun `最小卡顿记录用占位与默认动作`() {
        val f = QuickRecordService.makeMinimalStudyFrictionLog()
        assertEquals("未填写", f.plannedTask)
        assertEquals("只打开书", f.minimumNextStep)
    }

    @Test
    fun `所有最小记录都能过校验无error`() {
        assertTrue(QuickRecordService.minimalRecordsAreValid())
    }
}
