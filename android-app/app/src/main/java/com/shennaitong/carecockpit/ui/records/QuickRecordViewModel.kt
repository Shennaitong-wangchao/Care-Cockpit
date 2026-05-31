package com.shennaitong.carecockpit.ui.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.smartdefaults.QuickRecordService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// A7 一键补录 ViewModel（契约 WS-4.5）。对应 iOS RecordsHomeView 里的 quickRecord 逻辑：
// 难受时只点一下，落一笔最小合法记录（QuickRecordService 工厂），成功/失败都给一句轻量反馈，不弹窗打断。
@HiltViewModel
class QuickRecordViewModel @Inject constructor(
    private val repository: CareCockpitRepository
) : ViewModel() {

    // 一键补录反馈：message 为 null 表示尚未操作；failed 区分成功/失败文案颜色（对齐 iOS quickRecordFailed）。
    data class QuickRecordUiState(
        val message: String? = null,
        val failed: Boolean = false
    )

    private val _uiState = MutableStateFlow(QuickRecordUiState())
    val uiState: StateFlow<QuickRecordUiState> = _uiState.asStateFlow()

    fun quickSaveAnxietyEpisode() = run { repository.upsert(QuickRecordService.makeMinimalAnxietyEpisode()) }

    fun quickSaveMedicationLog() = run { repository.upsert(QuickRecordService.makeMinimalMedicationLog()) }

    fun quickSaveDailyCheckIn() = run { repository.upsert(QuickRecordService.makeMinimalDailyCheckIn()) }

    // 统一执行：落库成功给「已记下」提示，失败给「没记成」提示（文案逐字对齐 iOS）。
    private inline fun run(crossinline action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                _uiState.update { it.copy(failed = false, message = "已记下，去对应列表可以补充细节。") }
            } catch (t: Throwable) {
                _uiState.update { it.copy(failed = true, message = "没记成，请稍后再试一次。") }
            }
        }
    }
}
