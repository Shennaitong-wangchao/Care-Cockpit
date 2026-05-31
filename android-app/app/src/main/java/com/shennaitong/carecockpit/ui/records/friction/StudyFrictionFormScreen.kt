package com.shennaitong.carecockpit.ui.records.friction

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.ui.components.MultiSelectChipGroup
import com.shennaitong.carecockpit.ui.components.ValidationMessageList
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 启动困难表单页，对应 iOS StudyFrictionFormView。
 * 复用上一阶段已迁移的 StudyFrictionFormViewModel（@HiltViewModel）。
 * 保存成功（isSaved）后触发 onSaved 回调返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyFrictionFormScreen(
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    viewModel: StudyFrictionFormViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // isSaved 置位后关闭页面，对应 iOS save() 成功后 dismiss()。
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "新增启动困难" else "编辑启动困难") },
                navigationIcon = {
                    // 对应 iOS cancellationAction "取消"。
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "取消")
                    }
                },
                actions = {
                    // 对应 iOS confirmationAction "保存"。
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 顶部引导语，对应 iOS 首个 Section secondary 文案。
            Text(
                text = "先把下一步变小，小到身体愿意动一下。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 保存失败提示，对应 iOS saveError section。
            state.saveError?.let { error ->
                Text(
                    text = "保存失败：$error",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD98324)
                )
            }

            // 校验消息列表，对应 iOS ValidationMessageList section。
            if (state.validationMessages.isNotEmpty()) {
                ValidationMessageList(messages = state.validationMessages)
            }

            // ---- Section「任务」----
            SectionTitle("任务")
            DateTimeField(
                time = state.time,
                onTimeChange = viewModel::onTimeChange
            )
            // 科目下拉，对应 iOS Picker("科目")。
            DropdownField(
                label = "科目",
                value = state.subject,
                options = StudyFrictionFormViewModel.SUBJECT_OPTIONS,
                onValueChange = viewModel::onSubjectChange
            )
            // 计划任务多行输入，对应 iOS TextField("原本想做的任务", axis: .vertical)。
            OutlinedTextField(
                value = state.plannedTask,
                onValueChange = viewModel::onPlannedTaskChange,
                label = { Text("原本想做的任务") },
                minLines = 1,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // ---- Section「卡住的位置」----
            SectionTitle("卡住的位置")
            MultiSelectChipGroup(
                options = StudyFrictionFormViewModel.FRICTION_OPTIONS,
                selected = state.selectedFrictionTypes,
                onToggle = viewModel::onFrictionTypeToggle
            )

            // ---- Section「最小下一步」----
            SectionTitle("最小下一步")
            DropdownField(
                label = "最小下一步",
                value = state.minimumNextStep,
                options = MINIMUM_STEP_OPTIONS,
                onValueChange = viewModel::onMinimumNextStepChange
            )
            // 完成最小步开关，对应 iOS Toggle("完成了这个最小步")。
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("完成了这个最小步", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = state.completedMinimumStep,
                    onCheckedChange = viewModel::onCompletedMinimumStepChange
                )
            }

            // ---- Section「备注」----
            SectionTitle("备注")
            // 备注多行输入，placeholder 逐字对应 iOS TextEditor overlay 文案。
            TextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                placeholder = { Text("可选：当时的环境、身体或情绪") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp)
            )

            // 底部保存按钮（除顶部确认外，额外提供醒目入口）。
            Button(
                onClick = { viewModel.save() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存")
            }
        }
    }
}

// Section 小标题，对应 iOS Form 的 Section header。
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * 时间字段：点击弹出 Material3 DatePicker + TimePicker，对应 iOS DatePicker("时间")。
 * 选完日期再选时间，合成回 Instant。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeField(
    time: Instant,
    onTimeChange: (Instant) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    // 暂存用户选的日期，待时间选完后合并。
    var pendingDate by remember { mutableStateOf<LocalDate?>(null) }

    // 用 Box 叠一层透明可点击区域：禁用态的 OutlinedTextField 自身不响应点击。
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = DateUiFormatter.dateTime(time),
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text("时间") },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showDatePicker = true }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = time.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        // DatePicker 返回 UTC 当日零点 millis，取其 LocalDate。
                        pendingDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.of("UTC")).toLocalDate()
                    }
                    showDatePicker = false
                    showTimePicker = true
                }) { Text("下一步") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val current = time.atZone(zone)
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
                    val localDateTime = LocalDateTime.of(
                        date,
                        LocalTime.of(timePickerState.hour, timePickerState.minute)
                    )
                    onTimeChange(localDateTime.atZone(zone).toInstant())
                    showTimePicker = false
                    pendingDate = null
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            }
        ) {
            TimePicker(state = timePickerState)
        }
    }
}

/**
 * 通用下拉选择字段，基于 Material3 ExposedDropdownMenuBox，对应 iOS Picker。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownField(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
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

// 最小下一步可选项，逐字对应 iOS minimumStepOptions。
private val MINIMUM_STEP_OPTIONS = listOf(
    "只打开书", "只写标题", "只做一道选择题", "只整理明天计划", "只休息不判罪"
)

