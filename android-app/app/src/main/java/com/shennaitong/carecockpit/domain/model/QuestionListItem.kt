package com.shennaitong.carecockpit.domain.model

import java.util.UUID

// C3 问诊清单条目（对应 iOS QuestionListItem）。
// 内存生成、不入库、不进备份（契约 §3b C3：QuestionListItem 可不进备份）。
// 来源记录引用 sourceRef 仅用于 UI 标注「这条问题是基于哪类记录列出来的」，不携带敏感原文。
//
// 红线：question 文案只能来自模板化生成（QuestionListService），守 R5/R6——
// 只「想问医生……」式转介，不下诊断、不给用药增减建议、不连因果。
data class QuestionListItem(
    val id: UUID = UUID.randomUUID(),
    // 问题文案（模板化，已过合规）。
    val question: String,
    // 来源记录引用标识（如 "episode"/"medication"/"sleep"/"general"），仅作分组/标注用。
    val sourceRef: String,
    // 是否勾选「带进复查」。默认未勾选，用户主动选。
    val isChecked: Boolean = false
)
