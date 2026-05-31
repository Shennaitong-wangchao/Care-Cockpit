package com.shennaitong.carecockpit.core

import java.util.UUID

// 对应 iOS Core/ResultMessage.swift。UI 顶部反馈条的数据。
data class ResultMessage(
    val text: String,
    val kind: Kind,
    val id: UUID = UUID.randomUUID()
) {
    enum class Kind { SUCCESS, NOTICE, ERROR }
}
