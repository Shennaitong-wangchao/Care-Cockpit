package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.data.local.entity.DoseChangeEntity
import com.shennaitong.carecockpit.data.local.entity.DoseValueParser
import com.shennaitong.carecockpit.data.local.entity.MedicationItemEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemWithDoses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.util.UUID

/**
 * 迁移自 iOS CareCockpitTests/MedicationItemTests.swift。
 *
 * 纯单元可测部分：MedicationItemWithDoses.sortedDoseHistory / firstDose 与 DoseValueParser。
 * iOS 里 applyDose 的去重/裁剪空白/级联删除依赖 SwiftData context.save，等价逻辑在 Android
 * 落到 DAO（Room），归 Android 插桩测试，本文件不覆盖。这里通过直接构造用量历史，
 * 验证排序与映射结果等价于 iOS 用例（如 ["1片","0.5片"]、["2片","1片"]）。
 */
class MedicationItemTest {

    // 构造一条用量变更，changedAt 用相对偏移控制先后顺序。
    private fun doseChange(dose: String, itemId: UUID, secondsOffset: Long): DoseChangeEntity =
        DoseChangeEntity(
            id = UUID.randomUUID(),
            dose = dose,
            changedAt = Instant.parse("2024-01-01T00:00:00Z").plusSeconds(secondsOffset),
            itemId = itemId
        )

    // 对应 iOS testApplyDoseAppendsHistoryWhenDoseChanges 的历史顺序断言：["1片","0.5片"]。
    @Test
    fun sortedDoseHistory_ordersByChangedAtAscending() {
        val item = MedicationItemEntity(name = "劳拉西泮", currentDose = "0.5片")
        val withDoses = MedicationItemWithDoses(
            item = item,
            // 故意乱序传入，验证 sortedDoseHistory 会按 changedAt 升序排列。
            doseChanges = listOf(
                doseChange("0.5片", item.id, secondsOffset = 60),
                doseChange("1片", item.id, secondsOffset = 0)
            )
        )

        assertEquals(listOf("1片", "0.5片"), withDoses.sortedDoseHistory.map { it.dose })
    }

    // 对应 iOS testArchivePreservesDoseHistory 的历史顺序断言：["2片","1片"]，归档不影响历史。
    @Test
    fun sortedDoseHistory_preservedRegardlessOfArchive() {
        val item = MedicationItemEntity(name = "丙戊酸镁", currentDose = "1片", isArchived = true)
        val withDoses = MedicationItemWithDoses(
            item = item,
            doseChanges = listOf(
                doseChange("2片", item.id, secondsOffset = 0),
                doseChange("1片", item.id, secondsOffset = 60)
            )
        )

        assertEquals(listOf("2片", "1片"), withDoses.sortedDoseHistory.map { it.dose })
    }

    // firstDose 取时间最早的一条用量。
    @Test
    fun firstDose_returnsEarliestDose() {
        val item = MedicationItemEntity(name = "舍曲林", currentDose = "0.5片")
        val withDoses = MedicationItemWithDoses(
            item = item,
            doseChanges = listOf(
                doseChange("0.5片", item.id, secondsOffset = 120),
                doseChange("1片", item.id, secondsOffset = 0)
            )
        )

        assertEquals("1片", withDoses.firstDose)
    }

    // 无历史时 firstDose 为 null。
    @Test
    fun firstDose_isNullWhenNoHistory() {
        val item = MedicationItemEntity(name = "喹硫平")
        val withDoses = MedicationItemWithDoses(item = item, doseChanges = emptyList())

        assertNull(withDoses.firstDose)
    }

    // 对应 iOS testDoseValueParserExtractsNumbers。
    @Test
    fun doseValueParser_extractsNumbers() {
        assertEquals(0.5, DoseValueParser.value(from = "0.5片")!!, 0.0001)
        assertEquals(25.0, DoseValueParser.value(from = "25片")!!, 0.0001)
        assertEquals(0.25, DoseValueParser.value(from = "0.25g 每晚一次")!!, 0.0001)
        assertEquals(100.0, DoseValueParser.value(from = "100")!!, 0.0001)
    }

    // 对应 iOS testDoseValueParserReturnsNilForNonNumeric。
    @Test
    fun doseValueParser_returnsNullForNonNumeric() {
        assertNull(DoseValueParser.value(from = "按医嘱"))
        assertNull(DoseValueParser.value(from = ""))
        assertNull(DoseValueParser.value(from = "每晚一次"))
    }
}
