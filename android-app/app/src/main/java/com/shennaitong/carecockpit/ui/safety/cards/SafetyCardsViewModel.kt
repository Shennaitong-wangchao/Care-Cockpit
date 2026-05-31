package com.shennaitong.carecockpit.ui.safety.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.preferences.SafetyPlanStore
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.service.SafetyCardMigration
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

// 多张安全卡列表 UI 状态（服务 D5）。卡片实时来自 Room（已按 sortOrder 排序）。
data class SafetyCardsUiState(
    val cards: List<SafetyCard> = emptyList(),
    val isLoading: Boolean = true
)

/**
 * 安全计划多卡片 ViewModel（服务 D5）。
 * - 卡片流来自 repository.safetyCards（实时刷新）。
 * - 首次进入（库里一张卡都没有）且旧单一安全计划非空时，自动把旧计划迁移成多张卡（守 R10 向后兼容）。
 *   迁移只跑一次：迁移完库里就有卡了，下次不再触发。
 * - 增 / 删 / 改单卡，sortOrder 维持稳定顺序。
 * 对应 iOS SafetyPlanView 的多卡片增强 + 旧计划迁移逻辑。
 */
@HiltViewModel
class SafetyCardsViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val safetyPlanStore: SafetyPlanStore
) : ViewModel() {

    val uiState: StateFlow<SafetyCardsUiState> = repository.safetyCards
        .map { SafetyCardsUiState(cards = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SafetyCardsUiState()
        )

    init {
        migrateLegacyPlanIfNeeded()
    }

    // 首次进入时迁移旧单一安全计划 → 多张安全卡。仅当库里无卡且旧计划非空时执行一次。
    private fun migrateLegacyPlanIfNeeded() {
        viewModelScope.launch {
            val existing = repository.getSafetyCards()
            if (existing.isNotEmpty()) return@launch
            val legacy = safetyPlanStore.load()
            if (legacy.isEmpty) return@launch
            val migrated = SafetyCardMigration.migrate(legacy)
            migrated.forEach { repository.upsert(it) }
        }
    }

    // 新增空白卡，sortOrder 接在末尾。
    fun addCard() {
        viewModelScope.launch {
            val nextOrder = (repository.getSafetyCards().maxOfOrNull { it.sortOrder } ?: -1) + 1
            repository.upsert(SafetyCard(sortOrder = nextOrder))
        }
    }

    // 保存单卡编辑（标题 / 正文 / 触发标签），写 updatedAt。
    fun updateCard(card: SafetyCard, title: String, content: String, triggerTags: List<String>) {
        viewModelScope.launch {
            repository.upsert(
                card.copy(
                    title = title,
                    content = content,
                    triggerTags = triggerTags,
                    updatedAt = Instant.now()
                )
            )
        }
    }

    fun deleteCard(card: SafetyCard) {
        viewModelScope.launch { repository.delete(card) }
    }
}
