package com.shennaitong.carecockpit.ui.records.episode

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.ui.components.MultiSelectChipGroup
import com.shennaitong.carecockpit.ui.components.ScorePickerView
import com.shennaitong.carecockpit.ui.components.TagInputField
import com.shennaitong.carecockpit.ui.components.ValidationMessageList
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

// 选项列表逐字对应 iOS AnxietyEpisodeFormView。
private val symptomOptions = listOf("心慌", "胸闷", "手抖", "头晕", "想哭", "害怕", "失控感", "呼吸急促", "胃不舒服", "其他")
private val triggerOptions = listOf("学习", "家庭", "身体不适", "睡眠不足", "人际关系", "任务太大", "药物相关", "不明原因", "其他")
private val copingOptions = listOf("睡觉", "呼吸练习", "喝水", "找家人", "找医生/咨询师", "服药", "出门短距离走走", "暂停学习", "其他")

// 对应 iOS AnxietyEpisodeFormView：焦虑发作记录的新增/编辑表单。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnxietyEpisodeFormScreen(
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    viewModel: AnxietyEpisodeFormViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()

    // A8 存为模板对话框的开关与输入。
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }

    // 保存成功后触发 onSaved 回调返回（对应 iOS save 成功后 dismiss）。
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "新增焦虑发作" else "编辑焦虑发作") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Filled.Close, contentDescription = "取消")
                    }
                },
                actions = {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 顶部说明，对应 iOS 首个 Section。
            Text(
                text = "只记录发生了什么，不需要把原因说清楚。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // A8 模板一键带出：展示该类型已存模板，点一下把内容填进表单（仍可改后再保存）。
            if (templates.isNotEmpty()) {
                FormSectionTitle("从模板带出")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    templates.forEach { template ->
                        AssistChip(
                            onClick = { viewModel.applyTemplate(template) },
                            label = { Text(template.name) }
                        )
                    }
                }
                HorizontalDivider()
            }

            // 保存失败提示，对应 iOS saveError Section。
            state.saveError?.let { error ->
                Text(
                    text = "保存失败：$error",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // 校验消息列表，对应 iOS displayedValidationMessages Section。
            if (state.displayedValidationMessages.isNotEmpty()) {
                ValidationMessageList(messages = state.displayedValidationMessages)
            }

            // 时间 Section。
            FormSectionTitle("时间")
            InstantPickerRow(
                label = "开始时间",
                instant = state.startTime,
                onInstantChange = viewModel::onStartTimeChange
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("记录结束时间", modifier = Modifier.weight(1f))
                Switch(
                    checked = state.hasEndTime,
                    onCheckedChange = viewModel::onHasEndTimeChange
                )
            }
            if (state.hasEndTime) {
                InstantPickerRow(
                    label = "结束时间",
                    instant = state.endTime,
                    onInstantChange = viewModel::onEndTimeChange
                )
            }

            HorizontalDivider()

            // 强度 Section。
            FormSectionTitle("强度")
            ScorePickerView(
                title = "焦虑强度",
                score = state.intensity,
                onScoreChange = viewModel::onIntensityChange,
                caption = "0 很低，10 很强"
            )

            HorizontalDivider()

            // 症状 Section。
            FormSectionTitle("症状")
            MultiSelectChipGroup(
                options = symptomOptions,
                selected = state.selectedSymptoms,
                onToggle = viewModel::onToggleSymptom
            )

            HorizontalDivider()

            // 触发因素 Section。
            FormSectionTitle("触发因素")
            MultiSelectChipGroup(
                options = triggerOptions,
                selected = state.selectedTriggers,
                onToggle = viewModel::onToggleTrigger
            )

            HorizontalDivider()

            // 缓解方式 Section。
            FormSectionTitle("缓解方式")
            MultiSelectChipGroup(
                options = copingOptions,
                selected = state.selectedCopingActions,
                onToggle = viewModel::onToggleCopingAction
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("这次有按医嘱服药记录", modifier = Modifier.weight(1f))
                Switch(
                    checked = state.medicationTaken,
                    onCheckedChange = viewModel::onMedicationTakenChange
                )
            }

            HorizontalDivider()

            // 备注 Section。
            FormSectionTitle("备注")
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                minLines = 4,
                placeholder = { Text("可选：补充环境、持续时间或身体感受") }
            )

            HorizontalDivider()

            // 标签 Section（B6 自由文本标签，便于之后按标签自由探索）。
            FormSectionTitle("标签")
            TagInputField(
                tags = state.tags,
                onAddTag = viewModel::onAddTag,
                onRemoveTag = viewModel::onRemoveTag
            )

            // 底部保存按钮。
            Button(
                onClick = { viewModel.save() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存")
            }

            // A8 存为模板：把当前症状/触发/缓解组合存成可复用模板。
            OutlinedButton(
                onClick = {
                    templateName = "焦虑发作模板"
                    showSaveTemplateDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("把当前内容存为模板")
            }
        }
    }

    // A8 存为模板对话框：输入模板名后写入本地模板库（纯本机）。
    if (showSaveTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("存为模板") },
            text = {
                OutlinedTextField(
                    value = templateName,
                    onValueChange = { templateName = it },
                    singleLine = true,
                    placeholder = { Text("给模板起个名字，如「考试焦虑」") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = templateName.isNotBlank(),
                    onClick = {
                        viewModel.saveAsTemplate(templateName)
                        showSaveTemplateDialog = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text("取消") }
            }
        )
    }
}

// Section 标题，对应 iOS Form Section 的 header。
@Composable
private fun FormSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

// 时间选择行：显示当前日期+时间，点击分别弹出 Material3 DatePicker / TimePicker。
// Instant ↔ 本地时区互转，编辑后保留另一半分量（改日期不动时间，反之亦然）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstantPickerRow(
    label: String,
    instant: Instant,
    onInstantChange: (Instant) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { showDatePicker = true }) {
            Text(DateUiFormatter.dateMedium(instant))
        }
        OutlinedButton(onClick = { showTimePicker = true }) {
            Text(DateUiFormatter.timeShort(instant))
        }
    }

    // 日期选择对话框。
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = instant.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        // 取选中日期，保留原有的时分秒。
                        val pickedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.of("UTC"))
                            .toLocalDate()
                        val keptTime = instant.atZone(zone).toLocalTime()
                        onInstantChange(combine(pickedDate, keptTime, zone))
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // 时间选择对话框。
    if (showTimePicker) {
        val localTime = remember(instant) { instant.atZone(zone).toLocalTime() }
        val timePickerState = rememberTimePickerState(
            initialHour = localTime.hour,
            initialMinute = localTime.minute,
            is24Hour = true
        )
        TimePickerDialog(
            onDismiss = { showTimePicker = false },
            onConfirm = {
                // 取选中时分，保留原有的日期。
                val keptDate = instant.atZone(zone).toLocalDate()
                val pickedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                onInstantChange(combine(keptDate, pickedTime, zone))
                showTimePicker = false
            }
        ) {
            TimePicker(state = timePickerState)
        }
    }
}

// 把本地日期+时间合成回 Instant。
private fun combine(date: LocalDate, time: LocalTime, zone: ZoneId): Instant =
    date.atTime(time).atZone(zone).toInstant()

// Material3 暂未提供 TimePickerDialog 外壳，自建一个简单 Dialog 包裹。
@Composable
private fun TimePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "选择时间",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    textAlign = TextAlign.Start
                )
                content()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    TextButton(onClick = onConfirm) { Text("确定") }
                }
            }
        }
    }
}
