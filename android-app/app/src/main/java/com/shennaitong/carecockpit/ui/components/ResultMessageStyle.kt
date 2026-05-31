package com.shennaitong.carecockpit.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.shennaitong.carecockpit.core.ResultMessage
import com.shennaitong.carecockpit.ui.theme.ErrorRed
import com.shennaitong.carecockpit.ui.theme.NoticeAmber
import com.shennaitong.carecockpit.ui.theme.SuccessGreen
import androidx.compose.ui.graphics.Color

// ResultMessage 顶部反馈条用的颜色映射（success/notice/error）。供各列表页 Snackbar/横幅复用。
fun ResultMessage.Kind.tint(): Color = when (this) {
    ResultMessage.Kind.SUCCESS -> SuccessGreen
    ResultMessage.Kind.NOTICE -> NoticeAmber
    ResultMessage.Kind.ERROR -> ErrorRed
}
