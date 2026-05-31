package com.shennaitong.carecockpit.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

// 对应 iOS MedicationItem 与其 doseChanges 关系的读取视图。
data class MedicationItemWithDoses(
    @Embedded val item: MedicationItemEntity,
    @Relation(parentColumn = "id", entityColumn = "itemId")
    val doseChanges: List<DoseChangeEntity> = emptyList()
) {
    // 用量历史按时间升序，方便画时间线和比对（对应 iOS sortedDoseHistory）。
    val sortedDoseHistory: List<DoseChangeEntity>
        get() = doseChanges.sortedBy { it.changedAt }

    val firstDose: String?
        get() = sortedDoseHistory.firstOrNull()?.dose
}

// 对应 iOS DoseValueParser。从剂量文本里解析首个数值，画减药趋势用；无数字返回 null（如「按医嘱」）。
object DoseValueParser {
    private val numberRegex = Regex("""[0-9]+(?:\.[0-9]+)?""")

    fun value(from: String): Double? =
        numberRegex.find(from)?.value?.toDoubleOrNull()
}
