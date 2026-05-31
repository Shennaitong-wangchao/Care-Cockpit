package com.shennaitong.carecockpit.ui.records.friction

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 学习卡顿列表轻量 ViewModel：收集 repository.frictions 流，提供删除操作。
 * 对应 iOS StudyFrictionListView 里的 @Query 与 delete。
 */
@HiltViewModel
class StudyFrictionListViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 列表数据流，按 time 倒序（对应 iOS @Query(sort: \.time, order: .reverse)）。
    val logs: StateFlow<List<StudyFrictionLog>> = repository.frictions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // 删除单条记录，对应 iOS delete(at:) -> modelContext.delete。
    fun delete(log: StudyFrictionLog) {
        viewModelScope.launch {
            repository.delete(log)
        }
    }
}

/**
 * 启动困难列表页，对应 iOS StudyFrictionListView。
 * 导航回调由上层注入：新增、点击编辑、返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyFrictionListScreen(
    onAddClick: () -> Unit,
    onItemClick: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: StudyFrictionListViewModel = hiltViewModel()
) {
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("启动困难") },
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
                    text = "启动困难不是道德问题，先看见卡住的位置。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            if (logs.isEmpty()) {
                // 空状态，对应 iOS EmptyStateView。
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Add,
                        title = "暂无启动困难记录",
                        message = "卡住时，只记录一个最小下一步就够。"
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    // 右滑删除，对应 iOS .onDelete。
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                viewModel.delete(log)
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
                        StudyFrictionRow(
                            log = log,
                            onClick = { onItemClick(log.id.toString()) },
                            onDelete = { viewModel.delete(log) }
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// 单条列表行：摘要 + 溢出菜单删除（对应 iOS 的 NavigationLink label + 菜单删除入口）。
@Composable
private fun StudyFrictionRow(
    log: StudyFrictionLog,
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
            // 标题：时间（对应 iOS log.time.formatted(date:.abbreviated, time:.shortened)）。
            Text(
                text = DateUiFormatter.dateTime(log.time),
                style = MaterialTheme.typography.titleMedium
            )
            // 副标题："科目 · 最小下一步"，subject 为空回落 "未填科目"（逐字对应 iOS）。
            Text(
                text = "${log.subject ?: "未填科目"} · ${log.minimumNextStep}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
