package com.shennaitong.carecockpit.ui.records.medication

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.ui.components.MultiSelectChipGroup
import com.shennaitong.carecockpit.ui.components.ScorePickerView
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle
import com.shennaitong.carecockpit.ui.components.ValidationMessageList
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

// 原因可选项，逐字对应 iOS reasonOptions。
private val REASON_OPTIONS = listOf("焦虑发作", "睡前", "医生安排", "其他")

// 副作用可选项，逐字对应 iOS sideEffectOptions。
private val SIDE_EFFECT_OPTIONS = listOf("困倦", "头晕", "乏力", "注意力下降", "站不稳", "记忆模糊", "其他")

// 轻量 ViewModel：收集「我的药」可点选条目，对应 iOS @Query(sort: \MedicationItem.sortOrder) + pharmacyItems 过滤。
// 仅用于表单页展示快捷点选，不参与保存逻辑（保存仍走 MedicationLogFormViewModel）。
@HiltViewModel
class MedicationPharmacyItemsViewModel @Inject constructor(
    repository: CareCockpitRepository
) : ViewModel() {

    // 过滤未归档且药名非空的条目，并按 sortOrder 升序，对应 iOS pharmacyItems 计算属性。
    val pharmacyItems: StateFlow<List<MedicationItem>> = repository.medicationItems
        .map { list ->
            list.filter { !it.isArchived && it.name.trim().isNotEmpty() }
                .sortedBy { it.sortOrder }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/**
 * 用药记录表单页，对应 iOS MedicationLogFormView。
 * 复用上一阶段已迁移的 MedicationLogFormViewModel（@HiltViewModel，含编辑/新增逻辑）。
 * 保存成功（isSaved）后触发 onSaved 回调返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationLogFormScreen(
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    viewModel: MedicationLogFormViewModel = hiltViewModel(),
    pharmacyViewModel: MedicationPharmacyItemsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pharmacyItems by pharmacyViewModel.pharmacyItems.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()

    // A8 存为模板对话框的开关与输入。
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }

    // isSaved 置位后关闭页面，对应 iOS save() 成功后 dismiss()。
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "新增用药记录" else "编辑用药记录") },
                navigationIcon = {
                    // 对应 iOS cancellationAction「取消」。
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "取消")
                    }
                },
                actions = {
                    // 对应 iOS confirmationAction「保存」。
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
            // 顶部用药安全横幅，对应 iOS 首个 Section 的 SafetyBanner。
            SafetyBanner(
                text = "这里只记录用药情况，不能替你决定加药、减药或停药。用药调整一定要问医生。",
                style = SafetyBannerStyle.MEDICATION
            )

            // A8 模板一键带出：展示该类型已存模板，点一下把药名/剂量/原因/备注填进表单（仍可改后再保存）。
            if (templates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "从模板带出",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                }
            }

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

            // ---- Section「用药信息」----
            SectionTitle("用药信息")
            DateTimeField(
                time = state.time,
                onTimeChange = viewModel::onTimeChange
            )

            // 从我的药里点选（仅当存在可选药品时显示），对应 iOS pharmacyItems 横向滚动按钮组。
            if (pharmacyItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "从我的药里点选",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pharmacyItems.forEach { item ->
                            // 选中态：当前药名等于该条目名，对应 iOS tint(.accentColor) 高亮。
                            FilterChip(
                                selected = state.medicineName == item.name,
                                onClick = { viewModel.selectPharmacyItem(item) },
                                label = { Text(item.name) }
                            )
                        }
                    }
                }
            }

            // 药物名称输入，对应 iOS TextField("药物名称")（关闭自动首字母大写）。
            OutlinedTextField(
                value = state.medicineName,
                onValueChange = viewModel::onMedicineNameChange,
                label = { Text("药物名称") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth()
            )
            // 剂量输入，placeholder 逐字对应 iOS TextField("剂量，例如 1片 或 按医嘱")。
            OutlinedTextField(
                value = state.doseText,
                onValueChange = viewModel::onDoseTextChange,
                label = { Text("剂量，例如 1片 或 按医嘱") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // 原因下拉，对应 iOS Picker("原因")。
            DropdownField(
                label = "原因",
                value = state.reason,
                options = REASON_OPTIONS,
                onValueChange = viewModel::onReasonChange
            )

            // ---- Section「药后状态」----
            SectionTitle("药后状态")
            // 起效时间（分钟，数字键盘），对应 iOS TextField("起效时间（分钟，可选）", numberPad)。
            OutlinedTextField(
                value = state.effectOnsetMinutesText,
                onValueChange = viewModel::onEffectOnsetMinutesTextChange,
                label = { Text("起效时间（分钟，可选）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            // 镇静程度评分，对应 iOS ScorePickerView("镇静程度", caption: "0 没有，10 很强")。
            ScorePickerView(
                title = "镇静程度",
                score = state.sedationLevel,
                onScoreChange = viewModel::onSedationLevelChange,
                caption = "0 没有，10 很强"
            )
            // 镇静持续时间（小时，小数键盘），对应 iOS TextField("镇静持续时间（小时，可选）", decimalPad)。
            OutlinedTextField(
                value = state.sedationDurationHoursText,
                onValueChange = viewModel::onSedationDurationHoursTextChange,
                label = { Text("镇静持续时间（小时，可选）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            // 副作用多选，对应 iOS MultiSelectChipGroup(options: sideEffectOptions)。
            MultiSelectChipGroup(
                options = SIDE_EFFECT_OPTIONS,
                selected = state.selectedSideEffects,
                onToggle = viewModel::onSideEffectToggle
            )

            // ---- Section「备注」----
            SectionTitle("备注")
            // 备注多行输入，placeholder 逐字对应 iOS TextEditor overlay 文案。
            TextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                placeholder = { Text("可选：药后感受、困倦持续等") },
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

            // A8 存为模板：把当前药名/剂量/原因/备注存成高频模板，下次一键带出。
            OutlinedButton(
                onClick = {
                    // 默认名取当前药名，空则回退「用药模板」（对齐 iOS）。
                    templateName = state.medicineName.ifBlank { "用药模板" }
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
                    placeholder = { Text("给模板起个名字，如「晚间安定」") }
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

    OutlinedTextField(
        value = DateUiFormatter.dateTime(time),
        onValueChange = {},
        readOnly = true,
        enabled = false,
        label = { Text("时间") },
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDatePicker = true }
    )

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
                .menuAnchor()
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
