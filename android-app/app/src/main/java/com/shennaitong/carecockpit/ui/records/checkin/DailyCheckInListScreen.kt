package com.shennaitong.carecockpit.ui.records.checkin

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CalendarMonth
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
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

// 轻量列表 ViewModel：收集 repository.checkIns 流并提供删除操作。
// 对应 iOS DailyCheckInListView 用 @Query 读取 + modelContext.delete。
@HiltViewModel
class DailyCheckInListViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 按日期倒序，对应 iOS @Query(sort: \.date, order: .reverse)。
    val checkIns: StateFlow<List<DailyCheckIn>> = repository.checkIns
        .map { list -> list.sortedByDescending { it.date } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // 删除单条记录，对应 iOS delete(at:)。
    fun delete(checkIn: DailyCheckIn) {
        viewModelScope.launch { repository.delete(checkIn) }
    }
}

// 每日状态列表页。导航回调全部用 lambda 传入，屏幕本身不持有 NavController。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyCheckInListScreen(
    onAddClick: () -> Unit,
    onItemClick: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: DailyCheckInListViewModel = hiltViewModel()
) {
    val checkIns by viewModel.checkIns.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("每日状态") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 顶部「新增」入口，对应 iOS topBarTrailing 的 plus 按钮。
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
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 顶部说明区，对应 iOS 第一个 Section 的引导文案。
            item {
                Text(
                    text = "每天只需要一条轻量记录，帮助复查时看见整体趋势。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (checkIns.isEmpty()) {
                // 空状态，对应 iOS EmptyStateView。
                item {
                    EmptyStateView(
                        icon = Icons.Filled.CalendarMonth,
                        title = "暂无每日状态记录",
                        message = "先记录一条睡眠、精力和焦虑状态。"
                    )
                }
            } else {
                items(checkIns, key = { it.id.toString() }) { checkIn ->
                    DailyCheckInRow(
                        checkIn = checkIn,
                        onClick = { onItemClick(checkIn.id.toString()) },
                        onDelete = { viewModel.delete(checkIn) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

// 单条记录行：支持右滑删除（SwipeToDismissBox）与菜单删除（MoreVert）。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyCheckInRow(
    checkIn: DailyCheckIn,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            // 仅响应从右往左（EndToStart）滑动触发删除。
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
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
                    .background(Color(0xFFD98324).copy(alpha = 0.15f))
                    .padding(horizontal = 20.dp),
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
        DailyCheckInRowContent(checkIn = checkIn, onClick = onClick, onDelete = onDelete)
    }
}

@Composable
private fun DailyCheckInRowContent(
    checkIn: DailyCheckIn,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 日期标题，对应 iOS date.formatted(date: .abbreviated, time: .omitted)。
            Text(
                text = com.shennaitong.carecockpit.ui.util.DateUiFormatter.dateMedium(checkIn.date),
                style = MaterialTheme.typography.titleMedium
            )
            // 摘要：焦虑/精力/昨夜大致睡眠，逐字对照 iOS 文案。
            Text(
                text = "焦虑 ${checkIn.anxietyScore}/10 · 精力 ${checkIn.energyScore}/10 · 昨夜大致睡眠 ${
                    String.format(java.util.Locale.CHINA, "%.1f", checkIn.sleepHours)
                }h",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 菜单删除入口（与右滑删除并存）。
        Box {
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
