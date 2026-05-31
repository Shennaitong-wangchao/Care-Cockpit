package com.shennaitong.carecockpit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shennaitong.carecockpit.domain.validation.ValidationMessage
import com.shennaitong.carecockpit.domain.validation.ValidationSeverity

// 对应 iOS Components/ValidationMessageList.swift。表单校验提示列表（error 橙、warning 蓝）。
@Composable
fun ValidationMessageList(
    messages: List<ValidationMessage>,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty()) return
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        messages.forEach { message ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                val isError = message.severity == ValidationSeverity.ERROR
                Icon(
                    imageVector = if (isError) Icons.Filled.Error else Icons.Filled.Info,
                    contentDescription = null,
                    tint = if (isError) Color(0xFFD98324) else Color(0xFF2D6FB3)
                )
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
