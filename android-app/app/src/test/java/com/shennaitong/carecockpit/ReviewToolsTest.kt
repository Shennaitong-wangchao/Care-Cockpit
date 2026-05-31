package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DoseChange
import com.shennaitong.carecockpit.domain.model.ExportAudience
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RedactionLevel
import com.shennaitong.carecockpit.domain.service.ExportProfileService
import com.shennaitong.carecockpit.domain.service.ReviewTimelineService
import com.shennaitong.carecockpit.domain.service.TimelineEntryKind
import com.shennaitong.carecockpit.domain.service.VisitPrepService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

// C4 多受众导出 / C5 复查时间线 / C7 复查前准备的单测。
class ReviewToolsTest {

    private val now: Instant = Instant.ofEpochSecond(1_700_000_000L)
    private val zone: ZoneId = ZoneId.systemDefault()

    // ---- C4 ExportProfileService ----

    @Test
    fun testStrictRedactionHidesSensitiveFields() {
        val options = ExportProfileService.redactionOptions(RedactionLevel.STRICT)
        assertTrue(options.hidesMedicineName)
        assertTrue(options.hidesDose)
        assertTrue(options.hidesDetailedNotes)
        assertTrue(options.hidesEmergencyPhone)
        assertTrue(options.hidesExactTime)
    }

    @Test
    fun testMinimalRedactionHidesNothing() {
        val options = ExportProfileService.redactionOptions(RedactionLevel.MINIMAL)
        assertFalse(options.isRedacted)
    }

    @Test
    fun testFamilyProfileDefaults() {
        val profile = ExportProfileService.makeProfile(ExportAudience.FAMILY, now)
        assertEquals(RedactionLevel.STANDARD, profile.redactionLevel)
        // 家长默认不带用药明细类型。
        assertFalse(profile.includedDataTypes.contains(ExportProfileService.DataType.MEDICATION))
        assertTrue(profile.includedDataTypes.contains(ExportProfileService.DataType.ANXIETY))
    }

    @Test
    fun testProfileExcludesUnselectedDataTypes() {
        // 只带焦虑数据的档案：用药记录不应出现在导出里。
        val profile = ExportProfile(
            audience = ExportAudience.MYSELF,
            redactionLevel = RedactionLevel.MINIMAL,
            includedDataTypes = listOf(ExportProfileService.DataType.ANXIETY)
        )
        val markdown = ExportProfileService.generateMarkdown(
            profile = profile,
            episodes = listOf(AnxietyEpisode(startTime = now, intensity = 7, triggers = listOf("学习"))),
            medications = listOf(MedicationLog(time = now, medicineName = "保密药名XYZ", doseText = "1片")),
            checkIns = emptyList(),
            frictions = emptyList(),
            sleepSessions = emptyList(),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )
        assertFalse("未包含的用药类型不应出现", markdown.contains("保密药名XYZ"))
        assertTrue(markdown.contains("- 用药次数：0 次"))
    }

    @Test
    fun testStrictProfileRedactsMedicineName() {
        val profile = ExportProfileService.makeProfile(ExportAudience.FAMILY, now).copy(
            redactionLevel = RedactionLevel.STRICT,
            includedDataTypes = ExportProfileService.DataType.all
        )
        val markdown = ExportProfileService.generateMarkdown(
            profile = profile,
            episodes = emptyList(),
            medications = listOf(MedicationLog(time = now, medicineName = "保密药名XYZ", doseText = "1片", note = "私密备注ABC")),
            checkIns = emptyList(),
            frictions = emptyList(),
            sleepSessions = emptyList(),
            range = DateRange.LAST7,
            now = now,
            zone = zone
        )
        assertFalse(markdown.contains("保密药名XYZ"))
        assertFalse(markdown.contains("私密备注ABC"))
        assertTrue(markdown.contains("药物记录"))
    }

    // ---- C5 ReviewTimelineService ----

    @Test
    fun testTimelineMergesAndSortsDescending() {
        val episode = AnxietyEpisode(startTime = now.minusSeconds(7_200), intensity = 8)
        val medLog = MedicationLog(time = now.minusSeconds(3_600), medicineName = "药物A", doseText = "1片")
        val item = MedicationItem(
            name = "药物A",
            doseChanges = listOf(DoseChange(dose = "2片", changedAt = now))
        )

        val timeline = ReviewTimelineService.buildTimeline(
            episodes = listOf(episode),
            medications = listOf(medLog),
            medicationItems = listOf(item)
        )

        assertEquals(3, timeline.size)
        // 时间倒序：最近的剂量变更在最前。
        assertEquals(TimelineEntryKind.DOSE_CHANGE, timeline[0].kind)
        assertEquals(TimelineEntryKind.MEDICATION, timeline[1].kind)
        assertEquals(TimelineEntryKind.EPISODE, timeline[2].kind)
        assertTrue(timeline[0].detail.contains("2片"))
    }

    @Test
    fun testTimelineWindowFilter() {
        val episode = AnxietyEpisode(startTime = now.minusSeconds(100_000), intensity = 5)
        val recent = AnxietyEpisode(startTime = now, intensity = 6)
        val timeline = ReviewTimelineService.buildTimeline(
            episodes = listOf(episode, recent),
            medications = emptyList(),
            medicationItems = emptyList(),
            since = now.minusSeconds(3_600)
        )
        assertEquals(1, timeline.size)
        assertEquals(recent.id, timeline[0].sourceId)
    }

    @Test
    fun testTimelineEntryIdsAreStable() {
        val item = MedicationItem(name = "药物A", doseChanges = listOf(DoseChange(dose = "2片", changedAt = now)))
        val first = ReviewTimelineService.buildTimeline(emptyList(), emptyList(), listOf(item))
        val second = ReviewTimelineService.buildTimeline(emptyList(), emptyList(), listOf(item))
        assertEquals(first.map { it.id }, second.map { it.id })
    }

    // ---- C7 VisitPrepService ----

    @Test
    fun testVisitPrepMarksReadyItemsDone() {
        val settings = AppSettings(emergencyContactPhone = "13800000000", doctorNote = "上次交代复查")
        val items = VisitPrepService.generate(
            hasExportReady = true,
            hasQuestionList = true,
            settings = settings
        )
        assertTrue(items.isNotEmpty())
        // 已准备复查包/问诊清单/联系人/医嘱 → 对应项默认勾选。
        assertTrue(items.first { it.text.contains("复查包") }.isDone)
        assertTrue(items.first { it.text.contains("问题清单") }.isDone)
        assertTrue(items.first { it.text.contains("紧急联系人") }.isDone)
        assertTrue(items.first { it.text.contains("注意事项") }.isDone)
    }

    @Test
    fun testVisitPrepWithMissingDataLeavesItemsUndone() {
        val items = VisitPrepService.generate(
            hasExportReady = false,
            hasQuestionList = false,
            settings = null
        )
        assertFalse(items.first { it.text.contains("复查包") }.isDone)
        assertFalse(items.first { it.text.contains("紧急联系人") }.isDone)
        // id 确定性：同样输入两次 id 一致。
        val again = VisitPrepService.generate(false, false, null)
        assertEquals(items.map { it.id }, again.map { it.id })
    }
}
