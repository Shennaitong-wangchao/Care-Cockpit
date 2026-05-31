package com.shennaitong.carecockpit.ui.review

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.service.WeeklyReviewGenerator
import com.shennaitong.carecockpit.domain.service.WeeklyReviewSummary
import com.shennaitong.carecockpit.export.FileExportService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 周回顾页 ViewModel，对应 iOS WeeklyReviewView 里的四组 @Query + WeeklyReviewGenerator。
 * 合并仓库四条记录流，调 WeeklyReviewGenerator.generate(...) 生成结构化摘要。
 */
@HiltViewModel
class WeeklyReviewViewModel @Inject constructor(
    repository: CareCockpitRepository,
    private val fileExportService: FileExportService
) : ViewModel() {

    // 页面状态：summary 为空表示尚未生成（加载中）。
    data class UiState(
        val summary: WeeklyReviewSummary? = null
    )

    /**
     * 合并 episodes/medications/checkIns/frictions 四条流，
     * 每次任一记录变化都重新生成 WeeklyReviewSummary（对应 iOS 计算属性 markdown）。
     */
    val uiState: StateFlow<UiState> = combine(
        repository.episodes,
        repository.medications,
        repository.checkIns,
        repository.frictions
    ) { episodes, medications, checkIns, frictions ->
        UiState(
            summary = WeeklyReviewGenerator.generate(
                episodes = episodes,
                medications = medications,
                checkIns = checkIns,
                frictions = frictions
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState()
    )

    // 构造分享文本 Intent，对应 iOS ShareLink(item: markdown)。无摘要时返回 null。
    fun buildShareIntent(): Intent? {
        val markdown = uiState.value.summary?.markdown ?: return null
        return fileExportService.shareText(markdown)
    }
}
