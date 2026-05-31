package com.shennaitong.carecockpit.ui.report

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * 复查包预览区，对应 iOS ReportPreviewView。
 * 在可滚动容器里以等宽字体整体呈现 markdown 文本，文本可选中复制（对应 iOS textSelection(.enabled)）。
 * 圆角背景对应 iOS RoundedRectangle(cornerRadius: 8) + secondarySystemGroupedBackground。
 */
@Composable
fun ReportPreviewScreen(
    markdown: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            // 无障碍标签，逐字对应 iOS accessibilityLabel("复查包预览")。
            .semantics { contentDescription = "复查包预览" },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(8.dp)
    ) {
        SelectionContainer {
            Text(
                text = markdown,
                style = MaterialTheme.typography.bodyMedium,
                // 等宽字体，对应 iOS .font(.callout.monospaced())。
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            )
        }
    }
}
