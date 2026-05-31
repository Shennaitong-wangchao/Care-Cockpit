package com.shennaitong.carecockpit.domain.voice

// A3 语音速记的领域模型（契约 WS-4.2）。
// 与 iOS VoiceDraft 逐字段对齐（R9）。VoiceDraft 是「转写完成、尚未落库」的临时草稿，
// 不进备份（临时态），用户在预览页确认后才写入对应记录表单（不静默落库）。

// 语音草稿能落成的目标记录类型。
// 与现有五类记录一一对应，rawValue 双端共用（解析结果可序列化对拍）。
// 命名与 iOS VoiceRecordType 对齐。
enum class VoiceRecordType(val rawValue: String) {
    // 焦虑/惊恐发作记录。
    EPISODE("episode"),
    // 用药记录。
    MEDICATION("medication"),
    // 每日状态打卡。
    CHECK_IN("checkIn"),
    // 睡眠记录。
    SLEEP("sleep"),
    // 启动困难记录。
    FRICTION("friction"),
    // 无法判断类型时的兜底：交给用户在预览页手动选。
    UNKNOWN("unknown");

    companion object {
        // 解码未知/缺失值回退到 unknown，兼容脏数据与将来新增类型。
        fun decode(rawValue: String?): VoiceRecordType =
            entries.firstOrNull { it.rawValue == rawValue } ?: UNKNOWN
    }
}

// 一次语音速记的草稿结果。
// transcript：设备端转写出的原始文本（R1，绝不来自云）。
// targetType：意图解析判定的目标记录类型。
// confidence：转写置信度 [0,1]，由转写引擎给出（不可得时为 null）。
// isConfirmed：用户是否已在预览页确认。只有 confirmed 后上层才允许落库。
data class VoiceDraft(
    val transcript: String,
    val targetType: VoiceRecordType,
    val confidence: Float? = null,
    val isConfirmed: Boolean = false
) {
    // 转写文本去空白后是否为空（空草稿不允许进入确认/落库流程）。
    val isBlank: Boolean get() = transcript.isBlank()

    // 标记为已确认（用户在预览页点「确认」后调用）。
    fun confirmed(): VoiceDraft = copy(isConfirmed = true)
}
