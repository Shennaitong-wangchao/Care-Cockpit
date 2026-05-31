package com.shennaitong.carecockpit.ui.records.sleep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.data.local.entity.SleepSessionOptions
import com.shennaitong.carecockpit.ui.components.MultiSelectChipGroup
import com.shennaitong.carecockpit.ui.components.ScorePickerView
import com.shennaitong.carecockpit.ui.components.ValidationMessageList
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 睡眠记录表单页，对应 iOS SleepSessionFormView。
 * 复用上一阶段已迁移的 SleepSessionFormViewModel；保存成功（isSaved）后触发 onSaved 返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepSessionFormScreen(
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    viewModel: SleepSessionFormViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // 保存成功后回调返回（对应 iOS save() 返回 true 后 dismiss()）。
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                // 标题随新增/编辑切换，逐字对应 iOS。
                title = { Text(if (state.isNew) "新增睡眠记录" else "编辑睡眠记录") },
                navigationIcon = {
                    // 取消（对应 iOS cancellationAction「取消」）。
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Filled.Close, contentDescription = "取消")
                    }
                },
                actions = {
                    // 保存（对应 iOS confirmationAction「保存」）。
                    TextButton(onClick = { viewModel.save() }) {
                        Text("保存")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 顶部说明，对应 iOS 首个 Section 的 secondary 文案。
            Text(
                text = "睡眠记录只供观察和复诊沟通参考，不是医学判断。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 保存失败提示，对应 iOS saveError Section。
            state.saveError?.let { error ->
                Text(
                    text = "保存失败：$error",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD98324)
                )
            }

            // 校验消息（含实时 warning），对应 iOS displayedValidationMessages。
            if (state.displayedValidationMessages.isNotEmpty()) {
                ValidationMessageList(messages = state.displayedValidationMessages)
            }

            // === 快捷类型 ===
            SectionTitle("快捷类型")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTypeButton(title = "记录一次午睡", modifier = Modifier.weight(1f)) {
                    viewModel.onSleepTypeChange("午睡")
                }
                QuickTypeButton(title = "记录一次白天补觉", modifier = Modifier.weight(1f)) {
                    viewModel.onSleepTypeChange("白天补觉")
                }
                QuickTypeButton(title = "记录一次药后睡眠", modifier = Modifier.weight(1f)) {
                    viewModel.onSleepTypeChange("药后睡眠")
                    viewModel.onRelatedMedicationChange(true)
                }
            }

            HorizontalDivider()

            // === 时间与类型 ===
            SectionTitle("时间与类型")

            // 开始时间（对应 iOS DatePicker("开始时间")）。
            DateTimeField(
                label = "开始时间",
                instant = state.startTime,
                onChange = viewModel::onStartTimeChange
            )

            // 记录结束时间开关（对应 iOS Toggle("记录结束时间")）。
            ToggleRow(
                title = "记录结束时间",
                checked = state.hasEndTime,
                onCheckedChange = viewModel::onHasEndTimeChange
            )

            // 结束时间，仅在开关打开时显示（对应 iOS if hasEndTime）。
            if (state.hasEndTime) {
                DateTimeField(
                    label = "结束时间",
                    instant = state.endTime,
                    onChange = viewModel::onEndTimeChange
                )
            }

            // 睡眠类型下拉（对应 iOS Picker("睡眠类型")）。
            SleepTypeDropdown(
                selected = state.sleepType,
                onSelect = viewModel::onSleepTypeChange
            )

            HorizontalDivider()

            // === 评分 ===
            SectionTitle("评分")
            ScorePickerView(
                title = "睡眠质量",
                score = state.sleepQuality,
                onScoreChange = viewModel::onSleepQualityChange,
                caption = "0 很差，10 很好"
            )
            ScorePickerView(
                title = "醒后精力",
                score = state.wakeEnergy,
                onScoreChange = viewModel::onWakeEnergyChange,
                caption = "0 很低，10 很足"
            )
            ScorePickerView(
                title = "醒后情绪",
                score = state.wakeMood,
                onScoreChange = viewModel::onWakeMoodChange,
                caption = "0 很低，10 很好"
            )

            HorizontalDivider()

            // === 状态 ===
            SectionTitle("状态")
            // 入睡前状态多选（对应 iOS MultiSelectChipGroup "入睡前状态"）。
            MultiSelectChipGroup(
                title = "入睡前状态",
                options = SleepSessionOptions.preSleepStates,
                selected = state.preSleepState,
                onToggle = viewModel::onTogglePreSleepState
            )
            // 醒来后状态多选（对应 iOS MultiSelectChipGroup "醒来后状态"）。
            MultiSelectChipGroup(
                title = "醒来后状态",
                options = SleepSessionOptions.afterWakeStates,
                selected = state.afterWakeState,
                onToggle = viewModel::onToggleAfterWakeState
            )

            HorizontalDivider()

            // === 关联 ===
            SectionTitle("关联")
            ToggleRow(
                title = "是否与用药相关",
                checked = state.relatedMedication,
                onCheckedChange = viewModel::onRelatedMedicationChange
            )
            ToggleRow(
                title = "是否与焦虑相关",
                checked = state.relatedAnxiety,
                onCheckedChange = viewModel::onRelatedAnxietyChange
            )
            ToggleRow(
                title = "是否与身体不适相关",
                checked = state.relatedIllness,
                onCheckedChange = viewModel::onRelatedIllnessChange
            )

            HorizontalDivider()

            // === 备注 ===
            SectionTitle("备注")
            // 多行备注输入（对应 iOS TextEditor + 占位文案）。
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                placeholder = { Text("可选：睡前状态、醒后感受、环境等") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp)
            )

            // 底部保存按钮（除顶部确认外，再给一个明显的保存入口）。
            Button(
                onClick = { viewModel.save() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存")
            }

            Spacer(Modifier.padding(bottom = 8.dp))
        }
    }
}

// Section 小标题，对应 iOS Form 的 Section header。
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

// 快捷类型按钮（对应 iOS quickTypeButton，.bordered 风格 + footnote 字号）。
@Composable
private fun QuickTypeButton(
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Text(text = title, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

// 开关行：左标题右 Switch（对应 iOS Toggle）。
@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// 睡眠类型下拉选择（对应 iOS Picker，选项来自 SleepSessionOptions.sleepTypes）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTypeDropdown(
    selected: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("睡眠类型") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            SleepSessionOptions.sleepTypes.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type) },
                    onClick = {
                        onSelect(type)
                        expanded = false
                    }
                )
            }
        }
    }
}

// 日期+时间字段：展示用 DateUiFormatter，编辑用 Material3 DatePicker -> TimePicker。
// 对应 iOS DatePicker(selection: Instant)（默认含日期与时间）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeField(
    label: String,
    instant: Instant,
    onChange: (Instant) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    // 选完日期后暂存，等时间选完再合并成 Instant。
    var pendingDate by remember { mutableStateOf<LocalDate?>(null) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = { showDatePicker = true }) {
            Text(DateUiFormatter.dateTime(instant))
        }
    }

    val current = remember(instant) { instant.atZone(zone).toLocalDateTime() }

    // 日期选择对话框。
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = current.toLocalDate()
                .atStartOfDay(zone).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        // DatePicker 返回的是 UTC 当日零点；用 UTC 时区取回 LocalDate 避免偏移。
                        pendingDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.of("UTC")).toLocalDate()
                    }
                    showDatePicker = false
                    showTimePicker = true
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // 时间选择对话框（紧跟日期选择之后弹出）。
    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = current.hour,
            initialMinute = current.minute,
            is24Hour = true
        )
        DatePickerDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val date = pendingDate ?: current.toLocalDate()
                    val newDateTime = LocalDateTime.of(
                        date,
                        LocalTime.of(timePickerState.hour, timePickerState.minute)
                    )
                    onChange(newDateTime.atZone(zone).toInstant())
                    showTimePicker = false
                    pendingDate = null
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(state = timePickerState)
            }
        }
    }
}






