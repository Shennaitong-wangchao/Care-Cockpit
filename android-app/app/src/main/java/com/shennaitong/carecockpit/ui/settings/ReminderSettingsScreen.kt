package com.shennaitong.carecockpit.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

// 星期选项（1=周日 … 7=周六，沿用 iOS/Apple 口径）。文案逐字对应 iOS。
private val WEEKDAYS = listOf(
    1 to "周日", 2 to "周一", 3 to "周二", 4 to "周三",
    5 to "周四", 6 to "周五", 7 to "周六"
)

/**
 * 本地提醒设置页，对应 iOS ReminderSettingsView。
 * 三类提醒（每日记录 / 每周回顾 / 复查前准备）开关 + 时间/星期/复查日期选择，
 * 改动即保存到 ReminderSettingsStore 并调用 ReminderScheduler.reschedule。
 * Android 13+ 在开启任一提醒时申请 POST_NOTIFICATIONS 运行时权限。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsScreen(
    onBack: () -> Unit,
    viewModel: ReminderSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // POST_NOTIFICATIONS 运行时权限申请器（Android 13+）。
    // 用户授权后无需额外动作（设置已在开关回调里保存并调度）；拒绝则提示可稍后在系统设置开启。
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.onNotificationPermissionDenied()
        }
    }

    // 开启任一提醒前，确保已有通知权限：Android 13+ 未授权则发起申请。
    val ensureNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                // 对应 iOS navigationTitle("本地提醒")。
                title = { Text("本地提醒") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        ReminderSettingsContent(
            settings = state.settings,
            permissionMessage = state.permissionMessage,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            onDailyEnabledChange = { enabled ->
                if (enabled) ensureNotificationPermission()
                viewModel.onDailyEnabledChange(enabled)
            },
            onDailyTimeChange = viewModel::onDailyTimeChange,
            onWeeklyEnabledChange = { enabled ->
                if (enabled) ensureNotificationPermission()
                viewModel.onWeeklyEnabledChange(enabled)
            },
            onWeeklyWeekdayChange = viewModel::onWeeklyWeekdayChange,
            onWeeklyTimeChange = viewModel::onWeeklyTimeChange,
            onDoctorVisitEnabledChange = { enabled ->
                if (enabled) ensureNotificationPermission()
                viewModel.onDoctorVisitEnabledChange(enabled)
            },
            onDoctorVisitDateChange = viewModel::onDoctorVisitDateChange
        )
    }
}

// 无状态内容部分，便于预览。对应 iOS Form 的各 Section。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderSettingsContent(
    settings: ReminderSettingsDTO,
    permissionMessage: String?,
    modifier: Modifier = Modifier,
    onDailyEnabledChange: (Boolean) -> Unit,
    onDailyTimeChange: (Int, Int) -> Unit,
    onWeeklyEnabledChange: (Boolean) -> Unit,
    onWeeklyWeekdayChange: (Int) -> Unit,
    onWeeklyTimeChange: (Int, Int) -> Unit,
    onDoctorVisitEnabledChange: (Boolean) -> Unit,
    onDoctorVisitDateChange: (Instant) -> Unit
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.padding(top = 0.dp))

        // 顶部说明（对应 iOS 首个 Section 的 secondary 文案）。
        Text(
            text = "提醒默认关闭。开启后只使用系统本地通知，不联网、不上传，也不会提醒服药。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider()

        // === 每日状态记录 ===
        SectionTitle("每日状态记录")
        ToggleRow(
            title = "开启每日记录提醒",
            checked = settings.isDailyCheckInEnabled,
            onCheckedChange = onDailyEnabledChange
        )
        TimeField(
            label = "提醒时间",
            hour = settings.dailyHour,
            minute = settings.dailyMinute,
            enabled = settings.isDailyCheckInEnabled,
            onChange = onDailyTimeChange
        )

        HorizontalDivider()

        // === 每周回顾 ===
        SectionTitle("每周回顾")
        ToggleRow(
            title = "开启每周回顾提醒",
            checked = settings.isWeeklyReviewEnabled,
            onCheckedChange = onWeeklyEnabledChange
        )
        WeekdayDropdown(
            selected = settings.weeklyWeekday,
            enabled = settings.isWeeklyReviewEnabled,
            onSelect = onWeeklyWeekdayChange
        )
        TimeField(
            label = "提醒时间",
            hour = settings.weeklyHour,
            minute = settings.weeklyMinute,
            enabled = settings.isWeeklyReviewEnabled,
            onChange = onWeeklyTimeChange
        )

        HorizontalDivider()

        // === 复查前准备 ===
        SectionTitle("复查前准备")
        ToggleRow(
            title = "开启复查准备提醒",
            checked = settings.isDoctorVisitReminderEnabled,
            onCheckedChange = onDoctorVisitEnabledChange
        )
        DateTimeField(
            label = "复查提醒日期",
            // 默认展示 7 天后（对应 iOS doctorVisitDateBinding 的 get 兜底）。
            instant = settings.doctorVisitDate
                ?: Instant.now().plus(7, java.time.temporal.ChronoUnit.DAYS),
            enabled = settings.isDoctorVisitReminderEnabled,
            onChange = onDoctorVisitDateChange
        )

        // 底部反馈文案（对应 iOS permissionMessage Section）。
        permissionMessage?.let { message ->
            HorizontalDivider()
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.padding(bottom = 8.dp))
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

// 星期下拉选择（对应 iOS Picker("星期")），关闭对应开关时禁用。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekdayDropdown(
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = WEEKDAYS.firstOrNull { it.first == selected }?.second ?: "周日"
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text("星期") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false }
        ) {
            WEEKDAYS.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

// 仅时间字段（时/分）：展示用「HH:mm」，编辑用 Material3 TimePicker。
// 对应 iOS DatePicker(displayedComponents: .hourAndMinute)，关闭开关时禁用。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(
    label: String,
    hour: Int,
    minute: Int,
    enabled: Boolean,
    onChange: (Int, Int) -> Unit
) {
    var showTimePicker by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = { showTimePicker = true }, enabled = enabled) {
            // 以零填充展示「HH:mm」，与 24 小时制 TimePicker 一致。
            Text(String.format("%02d:%02d", hour, minute))
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = hour,
            initialMinute = minute,
            is24Hour = true
        )
        DatePickerDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(timePickerState.hour, timePickerState.minute)
                    showTimePicker = false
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

// 日期+时间字段：展示用 DateUiFormatter，编辑用 Material3 DatePicker -> TimePicker。
// 对应 iOS DatePicker(displayedComponents: [.date, .hourAndMinute])，关闭开关时禁用。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeField(
    label: String,
    instant: Instant,
    enabled: Boolean,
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
        OutlinedButton(onClick = { showDatePicker = true }, enabled = enabled) {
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
