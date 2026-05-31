package com.shennaitong.carecockpit.ui.records.sleep

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

// 睡眠记录列表轻量 ViewModel：收集 repository.sleepSessions 流，提供删除操作。
// 对应 iOS SleepSessionListView 里的 @Query 与 modelContext.delete。
@HiltViewModel
class SleepSessionListViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 列表数据流，按 startTime 倒序（对应 iOS @Query(sort: \.startTime, order: .reverse)）。
    val sessions: StateFlow<List<SleepSession>> = repository.sleepSessions
        .map { list -> list.sortedByDescending { it.startTime } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // 删除单条记录，对应 iOS delete(at:) -> modelContext.delete。
    fun delete(session: SleepSession) {
        viewModelScope.launch {
            repository.delete(session)
        }
    }
}

// 列表行时长文案，对应 iOS durationText：无时长回落「未记录时长」。
private fun durationText(session: SleepSession): String {
    val minutes = session.effectiveDurationMinutes ?: return "未记录时长"
    return "${minutes / 60}小时${minutes % 60}分"
}

/**
 * 睡眠记录列表页，对应 iOS SleepSessionListView。
 * 导航回调由上层注入：新增、点击编辑、返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepSessionListScreen(
    onAddClick: () -> Unit,
    onItemClick: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: SleepSessionListViewModel = hiltViewModel()
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("睡眠记录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = onAddClick) {
                        Icon(Icons.Filled.Add, contentDescription = "新增")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // 顶部引导语，对应 iOS 列表首个 Section 的 secondary 文案。
            item {
                Text(
                    text = "白天睡觉也算恢复，不是失败。先记录事实，不评价自己。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            if (sessions.isEmpty()) {
                // 空状态，对应 iOS EmptyStateView(systemImage: "moon.zzz", ...)。
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Bedtime,
                        title = "暂无睡眠记录",
                        message = "夜间睡眠、午睡、药后睡眠和补觉都可以记在这里。"
                    )
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    // 右滑删除，对应 iOS .onDelete。
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                viewModel.delete(session)
                                true
                            } else {
                                false
                            }
                        }
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "删除",
                                    tint = Color(0xFFD98324)
                                )
                            }
                        }
                    ) {
                        SleepSessionRow(
                            session = session,
                            onClick = { onItemClick(session.id.toString()) },
                            onDelete = { viewModel.delete(session) }
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// 单条列表行：摘要 + 溢出菜单删除（对应 iOS NavigationLink label + 菜单删除入口）。
@Composable
private fun SleepSessionRow(
    session: SleepSession,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // 标题：开始时间（对应 iOS session.startTime.formatted(date:.abbreviated, time:.shortened)）。
            Text(
                text = DateUiFormatter.dateTime(session.startTime),
                style = MaterialTheme.typography.titleMedium
            )
            // 副标题："类型 · 时长 · 醒来精力 x/10"，逐字对应 iOS。
            Text(
                text = "${session.sleepType} · ${durationText(session)} · 醒来精力 ${session.wakeEnergy}/10",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(modifier = Modifier.align(Alignment.CenterEnd)) {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "更多")
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("删除") },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}
