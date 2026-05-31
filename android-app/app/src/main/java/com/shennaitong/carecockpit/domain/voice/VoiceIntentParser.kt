package com.shennaitong.carecockpit.domain.voice

// A3 语音意图解析（契约 WS-4.2）。纯逻辑、无 IO、无平台依赖，可在 JVM 单测，
// 且为**双端共享规格的单一事实源**——iOS VoiceIntentParser.swift 必须逐条对齐本表（R9）。
//
// 职责边界：只做「这段转写文本想记哪一类记录」的轻量关键词判定，
// **绝不**做症状/剂量/评分等字段抽取，也绝不替用户落库。解析结果交给预览页，
// 用户确认后预填对应表单草稿（字段仍由用户在表单里点选/编辑）。
//
// 医疗边界（R5/R6/R8）：本解析器不产出任何诊断、用药增减或行为指令文案，
// 仅做记录类型的路由判定，不解释、不评判。
object VoiceIntentParser {

    // 各记录类型的中文关键词表。命中即计一分，取分最高者为目标类型。
    // **这张表是双端规格**：增删词条必须两端同步（R9）。词条全部小写化后比较。
    // 选词原则：高区分度、口语化、避免跨类歧义词（如「难受」太泛，不入表）。
    private val keywords: Map<VoiceRecordType, List<String>> = mapOf(
        VoiceRecordType.EPISODE to listOf(
            "发作", "惊恐", "焦虑", "恐慌", "心慌", "心悸", "喘不过气",
            "胸闷", "手抖", "崩溃", "panic"
        ),
        VoiceRecordType.MEDICATION to listOf(
            "吃药", "服药", "用药", "吃了药", "药", "片", "毫克", "mg",
            "劳拉", "舍曲林", "百忧解", "丸", "胶囊"
        ),
        VoiceRecordType.SLEEP to listOf(
            "睡", "睡觉", "睡眠", "入睡", "失眠", "醒", "起床", "午睡",
            "补觉", "做梦", "熬夜"
        ),
        VoiceRecordType.CHECK_IN to listOf(
            "状态", "打卡", "心情", "情绪", "精力", "今天感觉", "今日状态",
            "状态打卡", "每日"
        ),
        VoiceRecordType.FRICTION to listOf(
            "学习", "看书", "复习", "作业", "拖延", "卡住", "启动困难",
            "动不了", "写论文", "开始不了", "看不进去"
        )
    )

    // 解析结果（含命中的类型与各类型得分，便于调试与对拍测试断言）。
    data class Result(
        val type: VoiceRecordType,
        // 各类型命中得分快照（仅 > 0 的项），供测试逐字段对齐两端。
        val scores: Map<VoiceRecordType, Int>
    )

    // 解析转写文本，返回最可能的目标记录类型与得分明细。
    // 规则（双端一致）：
    // 1. 文本空白 → UNKNOWN（交用户手选）。
    // 2. 大小写无关：先整体小写化（英文词如 panic/mg 才能命中）。
    // 3. 每个关键词在文本中出现即给该类型 +1（多次出现仍按出现计，不按次数，避免长文本偏置）。
    // 4. 取最高分类型；并列或全 0 → UNKNOWN（不猜，让用户在预览页选）。
    fun parse(transcript: String): Result {
        val text = transcript.trim().lowercase()
        if (text.isEmpty()) {
            return Result(VoiceRecordType.UNKNOWN, emptyMap())
        }

        val scores = mutableMapOf<VoiceRecordType, Int>()
        for ((type, words) in keywords) {
            val hit = words.count { text.contains(it.lowercase()) }
            if (hit > 0) scores[type] = hit
        }

        if (scores.isEmpty()) {
            return Result(VoiceRecordType.UNKNOWN, emptyMap())
        }

        val maxScore = scores.values.max()
        val winners = scores.filterValues { it == maxScore }.keys
        // 唯一最高分才采纳；并列说明歧义，回退 UNKNOWN 让用户裁决（不替用户猜）。
        val type = if (winners.size == 1) winners.first() else VoiceRecordType.UNKNOWN

        return Result(type, scores.toMap())
    }

    // 便捷入口：把转写文本直接解析成 VoiceDraft（未确认态）。
    // 置信度由转写引擎单独提供，这里透传。
    fun draft(transcript: String, confidence: Float? = null): VoiceDraft {
        val result = parse(transcript)
        return VoiceDraft(
            transcript = transcript.trim(),
            targetType = result.type,
            confidence = confidence,
            isConfirmed = false
        )
    }
}
