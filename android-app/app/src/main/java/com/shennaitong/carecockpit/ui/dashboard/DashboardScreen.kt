package com.shennaitong.carecockpit.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle
import com.shennaitong.carecockpit.ui.util.DateUiFormatter

// 仪表盘卡片色板，对应 iOS 各 DashboardCard 的 tint，复用应用既有语义色。
private val TintOrange = Color(0xFFD98324)
private val TintGreen = Color(0xFF3E8E5A)
private val TintBlue = Color(0xFF2D6FB3)
private val TintPurple = Color(0xFF7E57C2)
private val TintTeal = Color(0xFF2C8C8C)

/**
 * 今日仪表盘，对应 iOS DashboardView。
 * 顶部今日概览 + 引导横幅 + 睡眠卡片 + 快捷记录入口。
 * 导航回调全部由上层注入（对应 iOS 的 sheet 跳转与 openReport）：
 * - onEditCheckIn：打开每日状态表单，传入今天已有记录 id（无则 null 表示新增）。
 * - onAddEpisode / onAddMedication / onAddSleep / onAddFriction：打开对应记录表单。
 * - onOpenReport：跳转复查包生成（对应 iOS openReport）。
 * - onOpenCrisis：打开危机界面（D1/D4），Dashboard 显著位置常驻入口（R7）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onEditCheckIn: (id: String?) -> Unit,
    onAddEpisode: () -> Unit,
    onAddMedication: () -> Unit,
    onAddSleep: () -> Unit,
    onAddFriction: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenCrisis: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardContent(
        uiState = uiState,
        onEditCheckIn = onEditCheckIn,
        onAddEpisode = onAddEpisode,
        onAddMedication = onAddMedication,
        onAddSleep = onAddSleep,
        onAddFriction = onAddFriction,
        onOpenReport = onOpenReport,
        onOpenCrisis = onOpenCrisis,
        modifier = modifier
    )
}

// 无状态展示部分，便于预览（对应约定中的 XxxContent 拆分）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardContent(
    uiState: DashboardUiState,
    onEditCheckIn: (id: String?) -> Unit,
    onAddEpisode: () -> Unit,
    onAddMedication: () -> Unit,
    onAddSleep: () -> Unit,
    onAddFriction: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenCrisis: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("今日状态") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 顶部引导语，对应 iOS 顶部 secondary 文案。
            Text(
                text = "先记录事实，不审判自己。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 危机入口：常驻显著位置，难受时一键直达求助界面（D1/D4，R7）。
            CrisisEntryButton(onOpenCrisis = onOpenCrisis)

            val todayCheckIn = uiState.todayCheckIn
            if (todayCheckIn != null) {
                TodaySummary(checkIn = todayCheckIn)
                Guidance(checkIn = todayCheckIn)
            } else {
                // 今天还没记录时的空状态，对应 iOS EmptyStateView。
                EmptyStateView(
                    icon = Icons.Filled.EditCalendar,
                    title = "今天还没有记录",
                    message = "今天还没有记录，先轻轻记一笔。"
                )
            }

            SleepCard(uiState = uiState, onAddSleep = onAddSleep)

            // 主操作：快速记录今日状态（编辑今天已有记录或新增）。
            Button(
                onClick = { onEditCheckIn(todayCheckIn?.id?.toString()) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.AddCircle,
                    contentDescription = null,
                    modifier = Modifier.clearAndSetSemantics { }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("快速记录今日状态")
            }

            // 快捷记录入口区。
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("快捷记录", style = MaterialTheme.typography.titleMedium)

                // 自适应两列网格用 Row 手工排布，逐行对应 iOS LazyVGrid 的入口顺序。
                QuickButtonRow(
                    left = { QuickButton("记录焦虑发作", Icons.Filled.MonitorHeart, onAddEpisode) },
                    right = { QuickButton("记录用药", Icons.Filled.Medication, onAddMedication) }
                )
                QuickButtonRow(
                    left = { QuickButton("记录睡眠", Icons.Filled.Bedtime, onAddSleep) },
                    right = { QuickButton("记录启动困难", Icons.Filled.EditNote, onAddFriction) }
                )
                QuickButtonRow(
                    left = { QuickButton("生成复查包", Icons.Filled.Description, onOpenReport) },
                    right = null
                )
            }
        }
    }
}

// 危机入口按钮：高对比、易点，常驻 Dashboard 顶部（R7）。点进一屏危机界面。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CrisisEntryButton(onOpenCrisis: () -> Unit) {
    Surface(
        onClick = onOpenCrisis,
        color = Color(0xFFB3261E).copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.SupportAgent,
                contentDescription = null,
                tint = Color(0xFFB3261E),
                modifier = Modifier.clearAndSetSemantics { }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "现在需要帮助",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "一键直达急救、紧急联系人和安全计划。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// 今日概览四张卡片，对应 iOS todaySummary。
@Composable
private fun TodaySummary(checkIn: DailyCheckIn) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardCard(
                title = "焦虑",
                value = "${checkIn.anxietyScore}/10",
                footnote = "一个数字，不代表全部的你。",
                icon = Icons.Filled.MonitorHeart,
                tint = TintOrange,
                modifier = Modifier.weight(1f)
            )
            DashboardCard(
                title = "精力",
                value = "${checkIn.energyScore}/10",
                footnote = "累了就休息，恢复也是进度。",
                icon = Icons.Filled.BatteryFull,
                tint = TintGreen,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardCard(
                title = "睡眠",
                value = String.format("%.1f 小时", checkIn.sleepHours),
                footnote = "质量 ${checkIn.sleepQuality}/10",
                icon = Icons.Filled.Bedtime,
                tint = TintBlue,
                modifier = Modifier.weight(1f)
            )
            DashboardCard(
                title = "启动困难",
                value = "${checkIn.startupDifficulty}/10",
                footnote = "先从最小的一步开始。",
                icon = Icons.Filled.DirectionsWalk,
                tint = TintPurple,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// 引导横幅区，对应 iOS guidance(for:)：按阈值显示安全提示。
@Composable
private fun Guidance(checkIn: DailyCheckIn) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (checkIn.anxietyScore >= 7) {
            SafetyBanner(text = "今天焦虑比较高，先把任务难度降下来。", style = SafetyBannerStyle.NOTICE)
        }
        if (checkIn.energyScore <= 3) {
            SafetyBanner(text = "今天精力不够，先照顾好自己，别硬撑。", style = SafetyBannerStyle.CALM)
        }
        if (checkIn.startupDifficulty >= 7) {
            SafetyBanner(text = "启动困难不是你的错，先从最小的一步开始。", style = SafetyBannerStyle.NOTICE)
        }
    }
}

// 睡眠卡片，对应 iOS sleepCard：标题行 + 记录睡眠按钮，今日有/无记录两种态。
@Composable
private fun SleepCard(
    uiState: DashboardUiState,
    onAddSleep: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 标题行：左侧「睡眠」+ 右侧「记录睡眠」按钮。
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Bedtime,
                    contentDescription = null,
                    tint = TintBlue,
                    modifier = Modifier.clearAndSetSemantics { }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("睡眠", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onAddSleep) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("记录睡眠")
                }
            }

            if (uiState.todaySleepSessions.isEmpty()) {
                Text(
                    text = "今天还没有记录睡眠。晚上睡的、午睡、补觉都可以记。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // 今日睡眠时长概览两张卡片，对应 iOS 内嵌 LazyVGrid。
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashboardCard(
                        title = "今天睡了多久",
                        value = durationText(uiState.totalSleepMinutes),
                        footnote = "按醒来时间算到今天",
                        icon = Icons.Filled.Schedule,
                        tint = TintBlue,
                        modifier = Modifier.weight(1f)
                    )
                    DashboardCard(
                        title = "白天小睡",
                        value = durationText(uiState.daytimeSleepMinutes),
                        footnote = "午睡、补觉和恢复性睡眠",
                        icon = Icons.Filled.WbSunny,
                        tint = TintTeal,
                        modifier = Modifier.weight(1f)
                    )
                }
                // 最近一次睡眠摘要，逐字对应 iOS 文案。
                val latest = uiState.latestSleep
                if (latest != null) {
                    val time = DateUiFormatter.timeShort(latest.endTime ?: latest.startTime)
                    val duration = durationText(latest.effectiveDurationMinutes ?: 0)
                    Text(
                        text = "最近一次睡眠：$time · ${latest.sleepType} · $duration · 醒来精力 ${latest.wakeEnergy}/10",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// 时长文案，对应 iOS durationText：<=0 显示「0分」，否则「Xh Ym」。
private fun durationText(minutes: Int): String {
    if (minutes <= 0) return "0分"
    return "${minutes / 60}h ${minutes % 60}m"
}

// 快捷记录两列一行布局。right 为 null 时左列占满，右侧留空（对应 iOS 自适应网格末行）。
@Composable
private fun QuickButtonRow(
    left: @Composable RowScope.() -> Unit,
    right: (@Composable RowScope.() -> Unit)?
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        left()
        if (right != null) {
            right()
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

// 单个快捷记录按钮，对应 iOS quickButton：图标 + 标题，最小高度 54。
@Composable
private fun RowScope.QuickButton(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 54.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.clearAndSetSemantics { }
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
    }
}
