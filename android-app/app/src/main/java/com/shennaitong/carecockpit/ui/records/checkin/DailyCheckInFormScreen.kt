package com.shennaitong.carecockpit.ui.records.checkin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.ui.components.ScorePickerView
import com.shennaitong.carecockpit.ui.components.ValidationMessageList
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import java.time.Instant

// 身体状态选项，逐字对照 iOS bodyStatusOptions。
private val bodyStatusOptions = listOf("未填写", "正常", "感冒", "头痛", "胃不舒服", "药后困倦", "其他")

// 每日状态表单页。复用上一阶段已迁移的 DailyCheckInFormViewModel（@HiltViewModel）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyCheckInFormScreen(
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    viewModel: DailyCheckInFormViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // 保存成功后触发 onSaved 返回，对应 iOS save() 成功后 dismiss()。
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "新增今日状态" else "编辑今日状态") },
                navigationIcon = {
                    // 取消按钮，对应 iOS cancellationAction。
                    TextButton(onClick = onCancel) { Text("取消") }
                },
                actions = {
                    // 保存按钮，对应 iOS confirmationAction。
                    TextButton(onClick = { viewModel.save() }) { Text("保存") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 顶部引导文案，对应 iOS 第一个 Section。
            Text(
                text = "10 秒内完成也可以，细节以后再补。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 保存失败提示，对应 iOS saveError section。
            if (state.saveError != null) {
                Text(
                    text = "保存失败：${state.saveError}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // 校验提示列表，对应 iOS displayedValidationMessages。
            if (state.displayedValidationMessages.isNotEmpty()) {
                ValidationMessageList(messages = state.displayedValidationMessages)
            }

            // ---- 日期 ----
            SectionHeader("日期")
            DatePickerField(
                value = state.date,
                onValueChange = viewModel::onDateChange
            )

            // ---- 分数 ----
            SectionHeader("分数")
            ScorePickerView(
                title = "心情分",
                score = state.moodScore,
                onScoreChange = viewModel::onMoodScoreChange,
                caption = "0 很低，10 很好"
            )
            ScorePickerView(
                title = "焦虑分",
                score = state.anxietyScore,
                onScoreChange = viewModel::onAnxietyScoreChange,
                caption = "0 很低，10 很高"
            )
            ScorePickerView(
                title = "精力分",
                score = state.energyScore,
                onScoreChange = viewModel::onEnergyScoreChange,
                caption = "0 很低，10 很足"
            )
            ScorePickerView(
                title = "启动困难",
                score = state.startupDifficulty,
                onScoreChange = viewModel::onStartupDifficultyChange,
                caption = "0 很容易开始，10 很难开始"
            )

            // ---- 昨夜大致睡眠 ----
            SectionHeader("昨夜大致睡眠")
            SleepHoursStepper(
                value = state.sleepHours,
                onValueChange = viewModel::onSleepHoursChange
            )
            ScorePickerView(
                title = "睡眠质量",
                score = state.sleepQuality,
                onScoreChange = viewModel::onSleepQualityChange,
                caption = "0 很差，10 很好"
            )
            Text(
                text = "更详细的夜间睡眠、午睡和白天补觉，请在睡眠记录中填写。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ---- 身体状态 ----
            SectionHeader("身体状态")
            BodyStatusPicker(
                value = state.bodyStatus,
                onValueChange = viewModel::onBodyStatusChange
            )

            // ---- 备注 ----
            SectionHeader("备注")
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                // 占位文案，对应 iOS TextEditor overlay。
                placeholder = { Text("可选：今天影响状态的事") },
                minLines = 4
            )
        }
    }
}

// Section 小标题，对应 iOS Form 的 Section 标题样式。
@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

// 日期选择字段：点击弹出 Material3 DatePicker，对应 iOS DatePicker(displayedComponents: .date)。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerField(
    value: Instant,
    onValueChange: (Instant) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "记录日期", style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = { showDialog = true }) {
            Text(DateUiFormatter.dateMedium(value))
        }
    }

    if (showDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = value.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        // DatePicker 返回当日 UTC 零点毫秒，转回 Instant 保留所选日期。
                        onValueChange(Instant.ofEpochMilli(millis))
                    }
                    showDialog = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

// 昨夜大致睡眠步进器：0..24，步长 0.5，对应 iOS Stepper(in: 0...24, step: 0.5)。
@Composable
private fun SleepHoursStepper(
    value: Double,
    onValueChange: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "昨夜大致睡眠 ${String.format(java.util.Locale.CHINA, "%.1f", value)} 小时",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = { onValueChange((value - 0.5).coerceIn(0.0, 24.0)) },
            enabled = value > 0.0
        ) { Text("－") }
        Text(
            text = String.format(java.util.Locale.CHINA, "%.1f", value),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        OutlinedButton(
            onClick = { onValueChange((value + 0.5).coerceIn(0.0, 24.0)) },
            enabled = value < 24.0
        ) { Text("＋") }
    }
}

// 身体状态下拉选择，对应 iOS Picker。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyStatusPicker(
    value: String,
    onValueChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "身体状态", style = MaterialTheme.typography.bodyLarge)
        androidx.compose.foundation.layout.Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(value)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                bodyStatusOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onValueChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
