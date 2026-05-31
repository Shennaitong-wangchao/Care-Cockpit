package com.shennaitong.carecockpit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

// 对应 iOS Components/SafetyBanner.swift。安全/提示横幅，四种语义样式。
enum class SafetyBannerStyle(val tint: Color, val icon: ImageVector) {
    CALM(Color(0xFF3E8E5A), Icons.Filled.CheckCircle),
    NOTICE(Color(0xFF2D6FB3), Icons.Filled.Info),
    MEDICATION(Color(0xFF2C8C8C), Icons.Filled.Medication),
    URGENT(Color(0xFFD98324), Icons.Filled.Warning)
}

@Composable
fun SafetyBanner(
    text: String,
    modifier: Modifier = Modifier,
    style: SafetyBannerStyle = SafetyBannerStyle.NOTICE
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(style.tint.copy(alpha = 0.10f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.tint,
            modifier = Modifier.clearAndSetSemantics { }
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}
