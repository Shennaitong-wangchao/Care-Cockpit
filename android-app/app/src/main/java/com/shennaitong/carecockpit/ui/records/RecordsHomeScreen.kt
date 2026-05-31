package com.shennaitong.carecockpit.ui.records

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.ui.navigation.Routes

// 记录模块首页的入口卡片数据模型：标题、副标题、图标、点击后导航到的路由。
private data class RecordEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String
)

// 5 类记录 + 药房的入口列表。文案逐字保留 iOS 原文（RecordsHomeView + MedicationLogListView 的药房入口）。
private val recordEntries: List<RecordEntry> = listOf(
    // A3 语音速记入口（降摩擦）：按住说话，设备端转写，确认才落库。置顶方便难受时快速记一笔。
    RecordEntry(
        title = "语音速记",
        subtitle = "按住说话，本机转写，不上传",
        icon = Icons.Filled.Mic,
        route = Routes.VOICE_QUICK_NOTE
    ),
    RecordEntry(
        title = "焦虑/惊恐发作记录",
        subtitle = "快速点选症状、触发因素和缓解方式",
        icon = Icons.Filled.MonitorHeart,
        route = Routes.EPISODE_LIST
    ),
    RecordEntry(
        title = "用药记录",
        subtitle = "只记录吃了什么，不替你做决定",
        icon = Icons.Filled.Medication,
        route = Routes.MEDICATION_LIST
    ),
    RecordEntry(
        title = "每日状态",
        subtitle = "焦虑、精力、睡眠和启动困难",
        icon = Icons.Filled.CalendarMonth,
        route = Routes.CHECK_IN_LIST
    ),
    RecordEntry(
        title = "睡眠记录",
        subtitle = "夜间睡眠、午睡、药后和补觉",
        icon = Icons.Filled.Bedtime,
        route = Routes.SLEEP_LIST
    ),
    RecordEntry(
        title = "启动困难",
        subtitle = "卡住的时候，拆成最小的一步",
        icon = Icons.Filled.EditNote,
        route = Routes.FRICTION_LIST
    ),
    // 药房入口对应 iOS MedicationLogListView 顶部的「我的药」NavigationLink。
    RecordEntry(
        title = "我的药",
        subtitle = "管理在吃的药，记录时直接点选，回看减药过程",
        icon = Icons.Filled.MedicalServices,
        route = Routes.PHARMACY
    )
)

/**
 * 记录模块首页，对应 iOS RecordsHomeView。
 * 聚合入口：列出 5 类记录 + 药房的入口卡片，点击通过 onNavigate 回调（route 用 Routes 常量）。
 * 纯展示组件，无需 ViewModel——所有入口都是静态导航。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsHomeScreen(
    onNavigate: (route: String) -> Unit,
    modifier: Modifier = Modifier,
    quickRecordViewModel: QuickRecordViewModel = hiltViewModel()
) {
    val quickState by quickRecordViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text("记录") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 顶部提示文案，对应 iOS 列表首个 Section。
            item {
                Text(
                    text = "这条记录是给复查用的，不是给自己定罪。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // A7 事后补录：难受时只点一下，先落一笔最小合法记录，事后在对应列表里编辑补细节。
            // 对应 iOS RecordsHomeView「快速补录」Section（QuickRecordService）。
            item {
                QuickRecordSection(
                    message = quickState.message,
                    failed = quickState.failed,
                    onQuickEpisode = quickRecordViewModel::quickSaveAnxietyEpisode,
                    onQuickMedication = quickRecordViewModel::quickSaveMedicationLog,
                    onQuickCheckIn = quickRecordViewModel::quickSaveDailyCheckIn
                )
            }

            // 入口卡片列表。
            items(recordEntries, key = { it.route }) { entry ->
                RecordEntryRow(
                    entry = entry,
                    onClick = { onNavigate(entry.route) }
                )
            }
        }
    }
}

// A7 快速补录区：一句引导 + 三个一键补录按钮 + 操作反馈。文案逐字对齐 iOS。
@Composable
private fun QuickRecordSection(
    message: String?,
    failed: Boolean,
    onQuickEpisode: () -> Unit,
    onQuickMedication: () -> Unit,
    onQuickCheckIn: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "快速补录",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "难受时先点一下，记下「发生了」，细节晚点再补。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onQuickEpisode, modifier = Modifier.fillMaxWidth()) {
            Text("一键记一次发作")
        }
        OutlinedButton(onClick = onQuickMedication, modifier = Modifier.fillMaxWidth()) {
            Text("一键记一次用药")
        }
        OutlinedButton(onClick = onQuickCheckIn, modifier = Modifier.fillMaxWidth()) {
            Text("一键记今日状态")
        }
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// 单个入口卡片，对应 iOS recordRow：左侧图标 + 标题/副标题 + 右侧箭头。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordEntryRow(
    entry: RecordEntry,
    onClick: () -> Unit
) {
    Card(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 图标对辅助技术隐藏，对应 iOS .accessibilityHidden(true)。
            Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clearAndSetSemantics { }
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = entry.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics { }
            )
        }
    }
}
