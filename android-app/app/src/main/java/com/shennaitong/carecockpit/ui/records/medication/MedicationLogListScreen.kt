package com.shennaitong.carecockpit.ui.records.medication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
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
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

// 轻量列表 ViewModel：收集 repository.medications 流并提供删除操作。
// 对应 iOS MedicationLogListView 用 @Query 读取 + modelContext.delete。
@HiltViewModel
class MedicationLogListViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 按时间倒序，对应 iOS @Query(sort: \MedicationLog.time, order: .reverse)。
    val logs: StateFlow<List<MedicationLog>> = repository.medications
        .map { list -> list.sortedByDescending { it.time } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // 删除单条记录，对应 iOS delete(at:)。
    fun delete(log: MedicationLog) {
        viewModelScope.launch { repository.delete(log) }
    }
}

// 对应 iOS MedicationLogListView：用药记录列表页。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicationLogListScreen(
    onAddClick: () -> Unit,
    onItemClick: (UUID) -> Unit,
    onPharmacyClick: () -> Unit,
    onBack: () -> Unit,
    viewModel: MedicationLogListViewModel = hiltViewModel()
) {
    val logs by viewModel.logs.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("用药记录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 对应 iOS topBarTrailing 的「新增」按钮。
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 顶部用药安全横幅，对应 iOS 首个 Section 的 SafetyBanner。
            item {
                SafetyBanner(
                    text = "这里只记录用药情况，不能替你决定加药、减药或停药。用药调整一定要问医生。",
                    style = SafetyBannerStyle.MEDICATION
                )
            }

            // 「我的药」入口，对应 iOS NavigationLink -> PharmacyMenuView。
            item {
                PharmacyEntryRow(onClick = onPharmacyClick)
            }

            if (logs.isEmpty()) {
                // 空状态，对应 iOS EmptyStateView。
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Medication,
                        title = "暂无用药记录",
                        message = "只记录事实，不在这里做调整决定。"
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            // 左/右滑任一方向触发删除。
                            if (value == SwipeToDismissBoxValue.EndToStart ||
                                value == SwipeToDismissBoxValue.StartToEnd
                            ) {
                                viewModel.delete(log)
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
                        MedicationLogRow(
                            log = log,
                            onClick = { onItemClick(log.id) }
                        )
                    }
                }
            }
        }
    }
}

// 「我的药」入口行，对应 iOS Label("我的药" + 副标题)。
@Composable
private fun PharmacyEntryRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                RoundedCornerShape(8.dp)
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.MedicalServices,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = "我的药", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "管理在吃的药，记录时直接点选，回看减药过程",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// 单条用药记录摘要行，对应 iOS NavigationLink label。
@Composable
private fun MedicationLogRow(
    log: MedicationLog,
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
            text = DateUiFormatter.dateTime(log.time),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "${displayName(log.medicineName)} · ${log.doseText} · 镇静 ${log.sedationLevel}/10",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// 对应 iOS displayName(_:)：药名去空白后为空则占位「未填写药名」。
private fun displayName(value: String): String =
    value.trim().ifEmpty { "未填写药名" }
