package com.shennaitong.carecockpit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// 对应 iOS Components/ScorePickerView.swift。0-10 评分滑块，松手吸附整数。
// iOS 有 Slider + Stepper + 触感；Compose 用 Slider(steps=9) 已是离散吸附，省去手动 snapping。
@Composable
fun ScorePickerView(
    title: String,
    score: Int,
    onScoreChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null
) {
    Column(modifier = modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                if (caption != null) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "$score",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { stateDescription = "$title $score 分" }
            )
        }

        // value 用连续浮点，steps=9 让 0..10 共 11 个离散刻度，松手即吸附。
        // 无障碍：滑块带上标题做 contentDescription，TalkBack 才知道这是哪一项评分（仅文字数字不够）。
        Slider(
            value = score.toFloat(),
            onValueChange = { onScoreChange(it.roundToInt().coerceIn(0, 10)) },
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = title
                    stateDescription = "$score 分"
                }
        )
    }
}
