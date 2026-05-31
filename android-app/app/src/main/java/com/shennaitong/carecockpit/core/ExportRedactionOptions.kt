package com.shennaitong.carecockpit.core

import kotlinx.serialization.Serializable

// 对应 iOS Core/ExportRedactionOptions.swift。复查包/报告导出前的脱敏开关。
@Serializable
data class ExportRedactionOptions(
    val hidesMedicineName: Boolean = false,
    val hidesDose: Boolean = false,
    val hidesDetailedNotes: Boolean = false,
    val hidesEmergencyPhone: Boolean = false,
    val hidesExactTime: Boolean = false
) {
    val isRedacted: Boolean
        get() = hidesMedicineName || hidesDose || hidesDetailedNotes || hidesEmergencyPhone || hidesExactTime

    companion object {
        val NONE = ExportRedactionOptions()
    }
}
