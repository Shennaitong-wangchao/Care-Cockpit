package com.shennaitong.carecockpit.ui.records.pharmacy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shennaitong.carecockpit.data.local.entity.DoseValueParser
import com.shennaitong.carecockpit.domain.model.DoseChange
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.ui.components.EmptyStateView
import com.shennaitong.carecockpit.ui.util.DateUiFormatter
import java.util.UUID

// 药房菜单的内部导航状态：列表 / 单个药详情 / 表单（新增或编辑）。
// 对应 iOS 用 NavigationLink 进详情、用 .sheet 弹表单的交互，这里在单个 Screen 内用状态切换实现。
private sealed interface PharmacyScreenMode {
    data object List : PharmacyScreenMode
    data class Detail(val itemId: UUID) : PharmacyScreenMode
    data class Form(val itemId: UUID?) : PharmacyScreenMode
}

/**
 * 药房菜单页，对应 iOS PharmacyMenuView（含 MedicationItemDetailView、MedicationItemFormView）。
 * 管理「正在吃的药」与「已停用」，可新增/编辑药条目；改用量即自动存档（走 repository.applyDose）。
 * 单个药详情可回看用量历史与减药趋势小图。
 */
@Composable
fun PharmacyMenuScreen(
    onBack: () -> Unit,
    viewModel: PharmacyViewModel = hiltViewModel()
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    var mode by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.Saver(
            save = {
                when (it) {
                    is PharmacyScreenMode.List -> "list"
                    is PharmacyScreenMode.Detail -> "detail:${it.itemId}"
                    is PharmacyScreenMode.Form -> "form:${it.itemId ?: ""}"
                }
            },
            restore = { raw: String ->
                when {
                    raw.startsWith("detail:") -> PharmacyScreenMode.Detail(UUID.fromString(raw.removePrefix("detail:")))
                    raw.startsWith("form:") -> {
                        val id = raw.removePrefix("form:")
                        PharmacyScreenMode.Form(if (id.isEmpty()) null else UUID.fromString(id))
                    }
                    else -> PharmacyScreenMode.List
                }
            }
        )
    ) { mutableStateOf<PharmacyScreenMode>(PharmacyScreenMode.List) }

    // 根据当前模式分发到列表 / 详情 / 表单。详情与表单都从最新 items 流里按 id 取条目，
    // 这样 applyDose 等写操作后能实时刷新；若条目已被删除则回退到列表。
    when (val current = mode) {
        is PharmacyScreenMode.List -> {
            PharmacyListContent(
                items = items,
                onBack = onBack,
                onAddClick = { mode = PharmacyScreenMode.Form(itemId = null) },
                onItemClick = { item -> mode = PharmacyScreenMode.Detail(item.id) },
                onToggleArchive = viewModel::toggleArchive,
                onDelete = viewModel::delete
            )
        }

        is PharmacyScreenMode.Detail -> {
            val item = items.firstOrNull { it.id == current.itemId }
            if (item == null) {
                mode = PharmacyScreenMode.List
            } else {
                MedicationItemDetailContent(
                    item = item,
                    onBack = { mode = PharmacyScreenMode.List },
                    onEdit = { mode = PharmacyScreenMode.Form(itemId = item.id) },
                    onToggleArchive = { viewModel.toggleArchive(item) },
                    onDelete = {
                        viewModel.delete(item)
                        mode = PharmacyScreenMode.List
                    }
                )
            }
        }

        is PharmacyScreenMode.Form -> {
            val existing = current.itemId?.let { id -> items.firstOrNull { it.id == id } }
            MedicationItemFormContent(
                existing = existing,
                onCancel = { mode = PharmacyScreenMode.List },
                onSave = { name, currentDose, note, isArchived ->
                    viewModel.save(existing, name, currentDose, note, isArchived)
                    mode = PharmacyScreenMode.List
                }
            )
        }
    }
}

// 列表内容：顶部安慰文案 + 「正在吃的药」「已停用」两组，对应 iOS PharmacyMenuView.body。
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PharmacyListContent(
    items: List<MedicationItem>,
    onBack: () -> Unit,
    onAddClick: () -> Unit,
    onItemClick: (MedicationItem) -> Unit,
    onToggleArchive: (MedicationItem) -> Unit,
    onDelete: (MedicationItem) -> Unit
) {
    val activeItems = items.filter { !it.isArchived }
    val archivedItems = items.filter { it.isArchived }

    // 待删除确认的条目，对应 iOS itemPendingDeletion + alert。
    var itemPendingDeletion by remember { mutableStateOf<MedicationItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我的药") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 对应 iOS topBarTrailing 的「添加药物」按钮。
                    IconButton(onClick = onAddClick) {
                        Icon(Icons.Filled.Add, contentDescription = "添加药物")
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
            // 顶部安慰文案，对应 iOS 首个 Section。
            item {
                Text(
                    text = "减药是慢慢来的事，能记录下来就已经在往前走了。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activeItems.isEmpty() && archivedItems.isEmpty()) {
                // 空状态，对应 iOS EmptyStateView。
                item {
                    EmptyStateView(
                        icon = Icons.Filled.MedicalServices,
                        title = "还没有添加药物",
                        message = "把正在吃的药加进来，记用药时就能直接点选，用量变化也会自动留存。"
                    )
                }
            } else {
                if (activeItems.isNotEmpty()) {
                    item { SectionHeader("正在吃的药") }
                    items(activeItems, key = { it.id }) { item ->
                        MedicationItemRow(
                            item = item,
                            onClick = { onItemClick(item) },
                            onToggleArchive = { onToggleArchive(item) },
                            onDeleteRequest = { itemPendingDeletion = item }
                        )
                    }
                }
                if (archivedItems.isNotEmpty()) {
                    item { SectionHeader("已停用") }
                    items(archivedItems, key = { it.id }) { item ->
                        MedicationItemRow(
                            item = item,
                            onClick = { onItemClick(item) },
                            onToggleArchive = { onToggleArchive(item) },
                            onDeleteRequest = { itemPendingDeletion = item }
                        )
                    }
                }
            }
        }
    }

    // 删除确认弹窗，文案逐字对应 iOS alert("删除这个药物？")。
    itemPendingDeletion?.let { pending ->
        AlertDialog(
            onDismissRequest = { itemPendingDeletion = null },
            title = { Text("删除这个药物？") },
            text = {
                Text("删除会连同这个药的全部用量历史一起移除，无法恢复。如果只是停药，建议改用“标记为已停用”，历史会保留。")
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(pending)
                    itemPendingDeletion = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { itemPendingDeletion = null }) { Text("取消") }
            }
        )
    }
}

// Section 小标题，对应 iOS Section("正在吃的药") / Section("已停用") 的 header。
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp)
    )
}

/**
 * 单个药条目行：点击进详情，行内提供「停用/恢复」与「删除」操作。
 * 对应 iOS itemRow 的 NavigationLink + swipeActions（删除走确认弹窗，停用直接翻转）。
 */
@Composable
private fun MedicationItemRow(
    item: MedicationItem,
    onClick: () -> Unit,
    onToggleArchive: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 空名占位「未命名药物」，对应 iOS item.name.isEmpty ? "未命名药物"。
                Text(
                    text = item.name.ifEmpty { "未命名药物" },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = doseSummary(item),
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // 停用/恢复，对应 iOS swipeActions 里的「停用」「恢复」按钮（橙色）。
            TextButton(onClick = onToggleArchive) {
                Text(
                    text = if (item.isArchived) "恢复" else "停用",
                    color = Color(0xFFD98324)
                )
            }
            // 删除，对应 iOS swipeActions 里的 destructive「删除」。
            TextButton(onClick = onDeleteRequest) {
                Text(text = "删除", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// 用量摘要文案，逐行对应 iOS doseSummary(_:)。
private fun doseSummary(item: MedicationItem): String {
    val dose = item.currentDose.ifEmpty { "未填用量" }
    val first = item.firstDose
    return if (first != null && first != item.currentDose) {
        "当前 $dose · 起始 $first"
    } else {
        "当前 $dose"
    }
}

/**
 * 单个药详情：当前用量 + 减药比对 + 用量变化时间线，对应 iOS MedicationItemDetailView。
 * 用量历史 >= 2 个可解析数值点时，画一条减药趋势折线。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicationItemDetailContent(
    item: MedicationItem,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    // 用量历史按时间升序，对应 iOS item.sortedDoseHistory。
    val history = item.sortedDoseHistory
    // 能解析出数值的历史点，画减药趋势用；少于 2 个点不画图（对应 iOS chartPoints）。
    val chartPoints = remember(history) {
        history.mapNotNull { change ->
            DoseValueParser.value(change.dose)?.let { value -> change.changedAt to value }
        }
    }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                // 空名占位「药物详情」，对应 iOS navigationTitle(item.name.isEmpty ? "药物详情")。
                title = { Text(item.name.ifEmpty { "药物详情" }) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 对应 iOS topBarTrailing「编辑」。
                    TextButton(onClick = onEdit) { Text("编辑") }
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
            // 顶部说明文案，对应 iOS 首个 Section。
            Text(
                text = "这里只记录你和医生商量后的用量变化，本身不构成任何加减药建议。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ---- Section「当前」----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("当前")
                LabeledRow(label = "药物", value = item.name.ifEmpty { "未命名" })
                LabeledRow(label = "当前用量", value = item.currentDose.ifEmpty { "未填" })
                val first = item.firstDose
                if (first != null && first != item.currentDose) {
                    LabeledRow(label = "起始用量", value = first)
                }
                if (item.isArchived) {
                    LabeledRow(label = "状态", value = "已停用")
                }
            }

            // ---- Section「备注」（仅在备注非空时显示）----
            if (item.note.trim().isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("备注")
                    Text(text = item.note, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // ---- Section「用量变化」----
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader("用量变化")
                if (history.isEmpty()) {
                    Text(
                        text = "还没有用量变化记录。在药房菜单里调整用量时，会自动记下来。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // 趋势折线图，对应 iOS doseTrendChart（chartPoints.count >= 2 才画）。
                    if (chartPoints.size >= 2) {
                        DoseTrendChart(points = chartPoints.map { it.second })
                    }
                    // 用量变化时间线，逐条对应 iOS doseChangeRow，带与上一条的比对。
                    history.forEachIndexed { index, change ->
                        DoseChangeRow(
                            change = change,
                            previous = if (index > 0) history[index - 1] else null
                        )
                    }
                }
            }

            // ---- Section「操作」：停用/恢复 + 删除，对应 iOS detail 末尾 Section + footer。----
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onToggleArchive,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = if (item.isArchived) "恢复为正在吃" else "标记为已停用")
                    }
                }
                TextButton(
                    onClick = { showDeleteConfirmation = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "删除这个药物", color = MaterialTheme.colorScheme.error)
                    }
                }
                Text(
                    text = "停用会保留用量历史，方便以后回看；删除会连同历史一起移除，无法恢复。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // 删除确认弹窗，文案逐字对应 iOS detail 的 alert。
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("删除这个药物？") },
            text = {
                Text("删除会连同这个药的全部用量历史一起移除，无法恢复。如果只是停药，建议改用“标记为已停用”。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    onDelete()
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("取消") }
            }
        )
    }
}

// 标签 + 值 一行，对应 iOS LabeledContent。
@Composable
private fun LabeledRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 减药趋势折线图，对应 iOS doseTrendChart（Swift Charts 的 LineMark + PointMark）。
 * 用 Compose Canvas 手绘：按用量数值映射到纵轴，Y 轴含 0（对应 includesZero: true），等距分布在横轴。
 */
@Composable
private fun DoseTrendChart(points: List<Double>) {
    val lineColor = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "用量趋势",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (points.size < 2) return@Canvas
            // Y 轴范围含 0，对应 iOS .chartYScale(domain: .automatic(includesZero: true))。
            val maxValue = (points.maxOrNull() ?: 0.0).coerceAtLeast(0.0)
            val minValue = 0.0
            val range = (maxValue - minValue).takeIf { it > 0.0 } ?: 1.0
            val verticalPadding = 8.dp.toPx()
            val usableHeight = size.height - verticalPadding * 2
            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width

            // 把数值映射成屏幕坐标（数值越大越靠上）。
            val coords = points.mapIndexed { index, value ->
                val x = stepX * index
                val ratio = ((value - minValue) / range).toFloat()
                val y = verticalPadding + usableHeight * (1f - ratio)
                androidx.compose.ui.geometry.Offset(x, y)
            }

            // 折线，对应 LineMark（这里用直线段连接，足以直观回看趋势）。
            for (i in 0 until coords.size - 1) {
                drawLine(
                    color = lineColor,
                    start = coords[i],
                    end = coords[i + 1],
                    strokeWidth = 3.dp.toPx()
                )
            }
            // 数据点，对应 PointMark。
            coords.forEach { offset ->
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = offset)
            }
        }
        Text(
            text = "折线按用量里的数字绘制，仅供直观回看，不代表用药建议。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 单条用量变化行，对应 iOS doseChangeRow(_:previous:)。
 * 与上一条用量不同时，显示「由 X 调整」的比对信息。
 */
@Composable
private fun DoseChangeRow(change: DoseChange, previous: DoseChange?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = change.dose.ifEmpty { "未填" },
                style = MaterialTheme.typography.titleMedium
            )
            if (previous != null && previous.dose != change.dose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "由 ${previous.dose} 调整",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = DateUiFormatter.dateTime(change.changedAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 添加/编辑药条目表单，对应 iOS MedicationItemFormView。
 * 保存时校验药名非空（对应 iOS save 按钮 disabled 条件）；编辑模式改用量保存后会自动存档（在 ViewModel.save 里走 applyDose）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicationItemFormContent(
    existing: MedicationItem?,
    onCancel: () -> Unit,
    onSave: (name: String, currentDose: String, note: String, isArchived: Boolean) -> Unit
) {
    val isNew = existing == null
    // 表单字段，初值取自 existing（对应 iOS init 里的 _name/_currentDose/_note/_isArchived）。
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var currentDose by rememberSaveable(existing?.id) { mutableStateOf(existing?.currentDose ?: "") }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note ?: "") }
    var isArchived by rememberSaveable(existing?.id) { mutableStateOf(existing?.isArchived ?: false) }

    // 药名去空白后非空才允许保存，对应 iOS .disabled(name.trimmed.isEmpty)。
    val canSave = name.trim().isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "添加药物" else "编辑药物") },
                navigationIcon = {
                    // 对应 iOS cancellationAction「取消」。
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "取消")
                    }
                },
                actions = {
                    // 对应 iOS confirmationAction「保存」。
                    TextButton(
                        onClick = { onSave(name, currentDose, note, isArchived) },
                        enabled = canSave
                    ) { Text("保存") }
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
            // 顶部说明文案，对应 iOS 首个 Section。
            Text(
                text = "药房菜单只是帮你记下吃的药和用量，方便记录和复查，不替代任何医疗建议。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ---- Section「药物」----
            SectionHeader("药物")
            // 药名输入（关闭自动首字母大写），placeholder 逐字对应 iOS。
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("药物名称，例如 劳拉西泮") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth()
            )
            // 当前用量输入，placeholder 逐字对应 iOS。
            OutlinedTextField(
                value = currentDose,
                onValueChange = { currentDose = it },
                label = { Text("当前用量，例如 1片 / 半片 / 0.5片") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // 编辑模式提示改用量会自动存档，对应 iOS existingItem != nil 时的说明文案。
            if (!isNew) {
                Text(
                    text = "改了用量保存后，会自动记一条用量变化，方便回看减药过程。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ---- Section「备注」----
            SectionHeader("备注")
            // 备注多行输入，placeholder 逐字对应 iOS TextEditor overlay 文案。
            TextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("可选：服用时间、医生叮嘱等") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp)
            )

            // ---- Section「停用开关」（仅编辑模式显示）----
            if (!isNew) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "标记为已停用", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isArchived, onCheckedChange = { isArchived = it })
                }
                Text(
                    text = "停用后仍保留用量历史，不会删除记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

