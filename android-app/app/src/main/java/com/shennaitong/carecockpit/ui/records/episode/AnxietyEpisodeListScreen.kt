package com.shennaitong.carecockpit.ui.records.episode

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

// 轻量列表 ViewModel：收集 Repository 的 episodes 流并提供删除操作。
@HiltViewModel
class AnxietyEpisodeListViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 直接复用 Repository 的 episodes 流（已按 startTime 倒序由后端保证）。
    val episodes: StateFlow<List<AnxietyEpisode>> = repository.episodes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // 对应 iOS delete(at:)：通过 Repository.delete 移除记录。
    fun delete(episode: AnxietyEpisode) {
        viewModelScope.launch {
            repository.delete(episode)
        }
    }
}

// 对应 iOS AnxietyEpisodeListView：焦虑发作记录列表页。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnxietyEpisodeListScreen(
    onAddClick: () -> Unit,
    onItemClick: (UUID) -> Unit,
    onBack: () -> Unit,
    viewModel: AnxietyEpisodeListViewModel = hiltViewModel()
) {
    val episodes by viewModel.episodes.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("焦虑发作") },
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
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 顶部提示文案，对应 iOS 列表首个 Section。
            item {
                Text(
                    text = "焦虑发作时可以只点选，不需要打长字。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (episodes.isEmpty()) {
                // 空状态，对应 iOS EmptyStateView。
                item {
                    EmptyStateView(
                        icon = Icons.Filled.MonitorHeart,
                        title = "暂无焦虑发作记录",
                        message = "需要时点几下就好，不必解释完整。"
                    )
                }
            } else {
                items(episodes, key = { it.id }) { episode ->
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            // 右滑（EndToStart/StartToEnd 任一）触发删除。
                            if (value == SwipeToDismissBoxValue.EndToStart ||
                                value == SwipeToDismissBoxValue.StartToEnd
                            ) {
                                viewModel.delete(episode)
                                true
                            } else {
                                false
                            }
                        }
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFD98324).copy(alpha = 0.15f))
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "删除",
                                    tint = Color(0xFFD98324)
                                )
                            }
                        }
                    ) {
                        EpisodeRow(
                            episode = episode,
                            onClick = { onItemClick(episode.id) }
                        )
                    }
                }
            }
        }
    }
}

// 单条记录摘要行，对应 iOS NavigationLink label。
@Composable
private fun EpisodeRow(
    episode: AnxietyEpisode,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = DateUiFormatter.dateTime(episode.startTime),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "强度 ${episode.intensity}/10 · ${summary(episode.triggers)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// 对应 iOS summary(_:)：无触发因素时占位，否则取前 3 项用「、」连接。
private fun summary(values: List<String>): String =
    if (values.isEmpty()) "未记录触发因素" else values.take(3).joinToString("、")
