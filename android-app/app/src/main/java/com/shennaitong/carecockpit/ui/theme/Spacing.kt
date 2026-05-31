package com.shennaitong.carecockpit.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// 设计系统间距与圆角 token（WS-0.1）。
// 双端同值：dp 数值与 iOS Core/DesignTokens.swift 的 CGFloat 常量逐一对齐（契约 §4）。
// 本波只提供 token，不替换现有 View 里的硬编码，后续波次逐步收敛。

// 间距 token：xs=4 / sm=8 / md=12 / lg=16 / xl=24 / xxl=32（dp）。
object Spacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
}

// 圆角 token：sm=8 / md=12 / lg=16（dp）。
object Radii {
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
}
