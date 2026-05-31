package com.shennaitong.carecockpit.ui.records.pharmacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.MedicationItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * 药房菜单 ViewModel，对应 iOS PharmacyMenuView + MedicationItemDetailView + MedicationItemFormView 的写入逻辑。
 * 收集 repository.medicationItems 流（对应 iOS @Query(sort: \MedicationItem.sortOrder)），
 * 并提供 upsertItem / applyDose / delete / toggleArchive 等写操作。
 */
@HiltViewModel
class PharmacyViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 全部药条目，按 sortOrder 升序，对应 iOS @Query(sort: \MedicationItem.sortOrder)。
    // 正在吃 / 已停用 的拆分交给 UI 侧按 isArchived 过滤。
    val items: StateFlow<List<MedicationItem>> = repository.medicationItems
        .map { list -> list.sortedBy { it.sortOrder } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // 下一个排序号，对应 iOS (items.map(\.sortOrder).max() ?? -1) + 1。
    fun nextSortOrder(): Int = (items.value.maxOfOrNull { it.sortOrder } ?: -1) + 1

    /**
     * 保存药条目，逐行对应 iOS MedicationItemFormView.save()。
     * - 编辑：更新名称/备注/停用状态/当前用量，用量变化时自动追加一条历史（走 applyDose）。
     * - 新建：插入新条目，若用量非空则把首个用量作为历史起点（同样走 applyDose）。
     */
    fun save(
        existing: MedicationItem?,
        name: String,
        currentDose: String,
        note: String,
        isArchived: Boolean
    ) {
        val now = Instant.now()
        val trimmedName = name.trim()
        val trimmedDose = currentDose.trim()
        val trimmedNote = note.trim()

        viewModelScope.launch {
            if (existing != null) {
                // 先把名称/备注/停用状态等字段并入条目，再交给 applyDose 落库；
                // applyDose 会持久化整条更新并仅在用量变化时追加历史，避免重复存档。
                val updated = existing.copy(
                    name = trimmedName,
                    note = trimmedNote,
                    isArchived = isArchived,
                    currentDose = trimmedDose,
                    updatedAt = now
                )
                repository.applyDose(updated, trimmedDose, now)
            } else {
                val item = MedicationItem(
                    name = trimmedName,
                    currentDose = trimmedDose,
                    note = trimmedNote,
                    isArchived = isArchived,
                    sortOrder = nextSortOrder(),
                    createdAt = now,
                    updatedAt = now
                )
                // 新建时把首个非空用量作为历史起点；用量为空则只存条目本身（对应 iOS !trimmedDose.isEmpty() 判断）。
                if (trimmedDose.isNotEmpty()) {
                    repository.applyDose(item, trimmedDose, now)
                } else {
                    repository.upsertMedicationItem(item)
                }
            }
        }
    }

    // 改用量即存档，对应 iOS MedicationItem.applyDose。
    fun applyDose(item: MedicationItem, newDose: String) {
        viewModelScope.launch { repository.applyDose(item, newDose) }
    }

    // 直接 upsert 条目（不动用量历史），供切换停用状态等场景使用。
    fun upsertItem(item: MedicationItem) {
        viewModelScope.launch { repository.upsertMedicationItem(item) }
    }

    // 切换停用/恢复状态，对应 iOS toggleArchive：仅翻转 isArchived 并更新 updatedAt，保留用量历史。
    fun toggleArchive(item: MedicationItem) {
        upsertItem(item.copy(isArchived = !item.isArchived, updatedAt = Instant.now()))
    }

    // 删除条目（连同用量历史），对应 iOS modelContext.delete(item)。
    fun delete(item: MedicationItem) {
        viewModelScope.launch { repository.deleteMedicationItem(item) }
    }
}
