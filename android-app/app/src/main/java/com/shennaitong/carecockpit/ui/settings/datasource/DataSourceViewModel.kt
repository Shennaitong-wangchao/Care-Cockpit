package com.shennaitong.carecockpit.ui.settings.datasource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.SleepSource
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.platform.health.HealthAuthStatus
import com.shennaitong.carecockpit.platform.health.HealthDataProvider
import com.shennaitong.carecockpit.domain.service.SleepImportOutcome
import com.shennaitong.carecockpit.domain.service.SleepImporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

// 数据源与权限中心 UI 状态（X2，契约 §2），对应 iOS DataSourceViewModel 的可观察属性。
data class DataSourceUiState(
    // 睡眠来源占比。
    val manualCount: Int = 0,
    val importedCount: Int = 0,
    // 同意开关当前值（绑 AppSettings.healthDataConsent.sleep）。
    val sleepConsentEnabled: Boolean = false,
    // 系统授权状态与能力可用性。
    val authStatus: HealthAuthStatus = HealthAuthStatus.notDetermined,
    val isHealthAvailable: Boolean = false,
    // 进行中标志。
    val isSyncing: Boolean = false,
    val isRequestingAuthorization: Boolean = false,
    // 结果提示（成功/降级/失败），展示后由 UI 调 clearMessage 清除。
    val message: ResultBanner? = null
) {
    val total: Int get() = manualCount + importedCount

    // 自动导入占比（0..1）；无数据为 0。
    val importedFraction: Float
        get() = if (total == 0) 0f else importedCount.toFloat() / total.toFloat()

    // 授权状态中文展示，与 iOS authStatusText 逐字一致。
    val authStatusText: String
        get() = when (authStatus) {
            HealthAuthStatus.notDetermined -> "未询问"
            HealthAuthStatus.authorized -> "已授权读取"
            HealthAuthStatus.denied -> "已拒绝"
            HealthAuthStatus.unavailable -> "此设备不支持"
        }
}

// 结果提示载体，对应 iOS ResultMessage（kind 决定展示语气）。
data class ResultBanner(val text: String, val kind: Kind) {
    enum class Kind { SUCCESS, NOTICE, ERROR }
}

// __VIEWMODEL_ANCHOR__

/**
 * 数据源与权限中心 ViewModel（X2），对应 iOS DataSourceViewModel。
 * - 睡眠来源占比来自 repository.sleepSessions 流。
 * - 同意开关绑 AppSettings.healthDataConsent.sleep；开启走同意流（说明屏 → 系统授权 → 授权成功才写）。
 * - 立即同步调 SleepImporter（本波为降级占位，永远 Unavailable）。
 * - 删除所有导入数据只删 source=healthImport，手录不动；二次确认在 UI 侧。
 *
 * 红线：R1/R2 只落本机不外传；R12 能力缺失/未授权优雅降级，纯手录不受影响。
 */
@HiltViewModel
class DataSourceViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val healthDataProvider: HealthDataProvider,
    private val sleepImporter: SleepImporter
) : ViewModel() {

    // 能力/授权/进行中/提示等本地状态（非来自数据流的部分）。
    private val _localState = MutableStateFlow(LocalState())

    // 是否展示「开启前一屏说明」（同意流第 2 步）。
    private val _showConsentExplanation = MutableStateFlow(false)
    val showConsentExplanation: StateFlow<Boolean> = _showConsentExplanation

    // 合并：睡眠记录流（占比 + 当前 consent）+ 本地状态 → UI 状态。
    val uiState: StateFlow<DataSourceUiState> =
        combine(
            repository.sleepSessions,
            repository.settings,
            _localState
        ) { sessions, settings, local ->
            val manual = sessions.count { it.source == SleepSource.MANUAL }
            val imported = sessions.count { it.source == SleepSource.HEALTH_IMPORT }
            DataSourceUiState(
                manualCount = manual,
                importedCount = imported,
                sleepConsentEnabled = settings?.healthDataConsent?.sleep ?: false,
                authStatus = local.authStatus,
                isHealthAvailable = local.isHealthAvailable,
                isSyncing = local.isSyncing,
                isRequestingAuthorization = local.isRequestingAuthorization,
                message = local.message
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DataSourceUiState())

    init {
        refreshStatus()
    }

    // 刷新能力与授权状态（进入页面、回到前台时调）。
    fun refreshStatus() {
        viewModelScope.launch {
            val available = healthDataProvider.isAvailable()
            val status = healthDataProvider.authorizationStatus()
            _localState.update { it.copy(isHealthAvailable = available, authStatus = status) }
        }
    }

    /**
     * 「睡眠接入」开关变化处理。
     * - 打开：能力缺失直接给降级提示、开关保持关；否则弹说明屏（§1.3 第 2 步），授权成功才真正写入。
     * - 关闭：立即写 consent.sleep=false（不删已导入数据，删除是另一个显式操作）。
     */
    fun onToggleSleepConsent(enabled: Boolean) {
        if (enabled) {
            if (!_localState.value.isHealthAvailable) {
                _localState.update {
                    it.copy(message = ResultBanner(HEALTH_UNAVAILABLE_TEXT, ResultBanner.Kind.NOTICE))
                }
                return
            }
            _showConsentExplanation.value = true
        } else {
            viewModelScope.launch { setSleepConsent(false) }
        }
    }

    // 用户在说明屏点「继续」：触发系统授权，授权成功才写开关。
    fun confirmEnableSleepConsent() {
        _showConsentExplanation.value = false
        viewModelScope.launch {
            _localState.update { it.copy(isRequestingAuthorization = true) }
            val granted = healthDataProvider.requestAuthorization()
            val status = healthDataProvider.authorizationStatus()
            _localState.update { it.copy(isRequestingAuthorization = false, authStatus = status) }
            if (granted) {
                setSleepConsent(true)
                _localState.update {
                    it.copy(message = ResultBanner("已开启睡眠接入，可以点「立即同步」试试。", ResultBanner.Kind.SUCCESS))
                }
            } else {
                // 被拒/失败 → 降级，开关保持关闭，纯手录不受影响（R12）。
                setSleepConsent(false)
                _localState.update {
                    it.copy(message = ResultBanner(NOT_AUTHORIZED_TEXT, ResultBanner.Kind.NOTICE))
                }
            }
        }
    }

    // 用户在说明屏点「取消」：什么都不做，开关回到关闭。
    fun cancelEnableSleepConsent() {
        _showConsentExplanation.value = false
    }

    // 写入 consent.sleep 并持久化（无设置先建一条）。
    private suspend fun setSleepConsent(enabled: Boolean) {
        val current = repository.getSettings() ?: AppSettings(hasAcceptedDisclaimer = true)
        repository.upsertSettings(
            current.copy(
                healthDataConsent = current.healthDataConsent.copy(sleep = enabled),
                updatedAt = Instant.now()
            )
        )
    }

    // 立即同步：读 provider → 实现方做去重/归日/重叠决策 → 落库（只落本机，不外传）。
    fun syncNow() {
        if (_localState.value.isSyncing) return
        viewModelScope.launch {
            _localState.update { it.copy(isSyncing = true) }
            val existing = repository.getSleepSessions()
            val outcome = sleepImporter.runImport(existing)
            val status = healthDataProvider.authorizationStatus()
            _localState.update {
                it.copy(isSyncing = false, authStatus = status, message = messageFor(outcome))
            }
        }
    }

    // 删除全部 source=healthImport 的睡眠记录；手录一条不动。二次确认在 UI 侧。
    fun deleteAllImportedData() {
        viewModelScope.launch {
            val imported = repository.getSleepSessions().filter { it.source == SleepSource.HEALTH_IMPORT }
            if (imported.isEmpty()) {
                _localState.update {
                    it.copy(message = ResultBanner("目前没有自动导入的睡眠数据。", ResultBanner.Kind.NOTICE))
                }
                return@launch
            }
            imported.forEach { repository.delete(it) }
            _localState.update {
                it.copy(
                    message = ResultBanner(
                        "已删除 ${imported.size} 条自动导入的睡眠数据，手动记录不受影响。",
                        ResultBanner.Kind.SUCCESS
                    )
                )
            }
        }
    }

    // 提示展示后清除，避免重组重复弹出。
    fun clearMessage() {
        _localState.update { it.copy(message = null) }
    }

    // 把导入结果映射成给用户看的一句话（含降级语），与 iOS message(for:) 逐字一致。
    private fun messageFor(outcome: SleepImportOutcome): ResultBanner = when (outcome) {
        is SleepImportOutcome.Completed -> {
            val s = outcome.summary
            if (s.didChangeData) {
                ResultBanner(
                    "同步完成：新增 ${s.added} 条，更新 ${s.updated} 条，跳过 ${s.skipped} 条。",
                    ResultBanner.Kind.SUCCESS
                )
            } else {
                ResultBanner("已经是最新的了，没有需要导入的新睡眠数据。", ResultBanner.Kind.NOTICE)
            }
        }
        SleepImportOutcome.Unavailable -> ResultBanner(HEALTH_UNAVAILABLE_TEXT, ResultBanner.Kind.NOTICE)
        SleepImportOutcome.NotAuthorized -> ResultBanner(NOT_AUTHORIZED_TEXT, ResultBanner.Kind.NOTICE)
        is SleepImportOutcome.Failed -> ResultBanner("同步没成功：${outcome.message}", ResultBanner.Kind.ERROR)
    }

    // 仅来自本地操作（非数据流）的状态载体。
    private data class LocalState(
        val authStatus: HealthAuthStatus = HealthAuthStatus.notDetermined,
        val isHealthAvailable: Boolean = false,
        val isSyncing: Boolean = false,
        val isRequestingAuthorization: Boolean = false,
        val message: ResultBanner? = null
    )

    companion object {
        // 降级提示文案，与 iOS 逐字一致。
        const val HEALTH_UNAVAILABLE_TEXT = "这台设备暂时读不到系统里的睡眠数据，你仍然可以手动记录睡眠。"
        const val NOT_AUTHORIZED_TEXT = "还没拿到读取睡眠数据的授权。你可以在系统「健康」里授权，或继续手动记录。"
    }
}
