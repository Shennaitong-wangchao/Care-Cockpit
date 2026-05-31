package com.shennaitong.carecockpit.ui.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.backup.JSONExportService
import com.shennaitong.carecockpit.data.preferences.EntitlementStore
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.export.FileExportService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

// 设置主页 UI 状态：紧急信息、隐私锁开关、迁移恢复提示。
// 对应 iOS SettingsView 的 @State（emergencyContactName/Phone、doctorNote、isAppLockEnabled）
// 以及从 EntitlementStore 读出的迁移恢复信息。
data class SettingsUiState(
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val doctorNote: String = "",
    val isAppLockEnabled: Boolean = false,
    // 迁移恢复：旧库迁移失败被自动备份时为 true，对应 EntitlementStore.didRecoverFromMigration。
    val didRecoverFromMigration: Boolean = false,
    // 旧库备份所在路径（可能为空），对应 EntitlementStore.recoveredStorePath。
    val recoveredStorePath: String? = null
)

/**
 * 设置主页 ViewModel，对应 iOS SettingsView 的全部写入逻辑。
 * - 紧急联系人/医生备注随输入即时写入 repository.upsertSettings（对应 iOS onChange + saveSettings）。
 * - 隐私锁开关写 AppSettings.isAppLockEnabled（设备不可用验证时由 UI 侧拦截，回退 false）。
 * - 示例数据增删走 repository.insertSampleData/deleteSampleData。
 * - 清空全部数据：删除全部记录并清掉紧急信息与复查备注（对应 iOS clearAllData）。
 * - 迁移恢复提示从 EntitlementStore 读取（didRecoverFromMigration / recoveredStorePath）。
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: CareCockpitRepository,
    private val fileExportService: FileExportService,
    private val entitlementStore: EntitlementStore
) : ViewModel() {

    // 紧急信息草稿：随用户输入即时更新并落库。初值在首次收到 settings 流时回填。
    private val _draft = MutableStateFlow(EmergencyDraft())

    // 是否已用 settings 流回填过草稿，避免后续流更新覆盖用户正在输入的内容（对应 iOS 仅 onAppear 加载一次）。
    private var didLoadDraft = false

    // 迁移恢复信息（异步读出后写入）。
    private val _recovery = MutableStateFlow(RecoveryInfo())

    init {
        // 首次进入回填草稿（对应 iOS loadSettings）：无设置则先创建一条默认 AppSettings。
        viewModelScope.launch {
            val current = ensureSettings()
            if (!didLoadDraft) {
                didLoadDraft = true
                _draft.value = EmergencyDraft(
                    emergencyContactName = current.emergencyContactName ?: "",
                    emergencyContactPhone = current.emergencyContactPhone ?: "",
                    doctorNote = current.doctorNote ?: "",
                    isAppLockEnabled = current.isAppLockEnabled == true
                )
            }
        }
        // 读取迁移恢复信息（对应 EntitlementStore.didRecoverFromMigration / recoveredStorePath）。
        viewModelScope.launch {
            _recovery.value = RecoveryInfo(
                didRecover = entitlementStore.didRecoverFromMigration(),
                storePath = entitlementStore.recoveredStorePath()
            )
        }
    }

    // 合并草稿与迁移恢复信息为对外 UI 状态。
    val uiState: StateFlow<SettingsUiState> =
        combine(_draft, _recovery) { draft, recovery ->
            SettingsUiState(
                emergencyContactName = draft.emergencyContactName,
                emergencyContactPhone = draft.emergencyContactPhone,
                doctorNote = draft.doctorNote,
                isAppLockEnabled = draft.isAppLockEnabled,
                didRecoverFromMigration = recovery.didRecover,
                recoveredStorePath = recovery.storePath
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    // ---- 紧急信息编辑：每次输入即更新草稿并落库（对应 iOS onChange -> saveSettings）----

    fun onEmergencyContactNameChange(value: String) {
        _draft.update { it.copy(emergencyContactName = value) }
        saveSettings()
    }

    fun onEmergencyContactPhoneChange(value: String) {
        _draft.update { it.copy(emergencyContactPhone = value) }
        saveSettings()
    }

    fun onDoctorNoteChange(value: String) {
        _draft.update { it.copy(doctorNote = value) }
        saveSettings()
    }

    /**
     * 隐私锁开关。设备是否可用验证由 UI 侧（持有 Activity）判断后回传 enabled：
     * - 可用且开启 -> 写 true；关闭 -> 写 false。
     * - 设备不可用时 UI 不会调到这里开启，而是弹「无法启用启动验证」提示（对应 iOS updateAppLock）。
     */
    fun onAppLockChange(enabled: Boolean) {
        _draft.update { it.copy(isAppLockEnabled = enabled) }
        saveSettings()
    }

    // 把当前草稿写入 AppSettings（空白归一化为 null），对应 iOS saveSettings + trimmedOrNil。
    private fun saveSettings() {
        val draft = _draft.value
        viewModelScope.launch {
            val current = ensureSettings()
            repository.upsertSettings(
                current.copy(
                    emergencyContactName = draft.emergencyContactName.trimmedOrNull(),
                    emergencyContactPhone = draft.emergencyContactPhone.trimmedOrNull(),
                    doctorNote = draft.doctorNote.trimmedOrNull(),
                    isAppLockEnabled = draft.isAppLockEnabled,
                    updatedAt = Instant.now()
                )
            )
        }
    }

    // ---- 示例数据：先清后插（添加）/ 仅清（清除），对应 iOS「添加示例数据」「清除示例数据」----

    // 添加示例数据：先删旧示例再插入，避免重复（对应 iOS 先 deleteSampleData 再 insertSampleData）。
    fun reloadSampleData() {
        viewModelScope.launch {
            repository.deleteSampleData()
            repository.insertSampleData()
        }
    }

    // 清除示例数据：只删带标记的示例记录，不影响真实记录。
    fun clearSampleData() {
        viewModelScope.launch { repository.deleteSampleData() }
    }

    // ---- 清空全部数据：删除全部记录并清空紧急信息与复查备注（对应 iOS clearAllData）----
    fun clearAllData() {
        viewModelScope.launch {
            // 逐类删除全部记录（一次性读取后删除，对应 iOS forEach(modelContext.delete)）。
            repository.getCheckIns().forEach { repository.delete(it) }
            repository.getEpisodes().forEach { repository.delete(it) }
            repository.getMedications().forEach { repository.delete(it) }
            repository.getFrictions().forEach { repository.delete(it) }
            repository.getSleepSessions().forEach { repository.delete(it) }

            // 清掉紧急联系人与复查备注，保留 hasAcceptedDisclaimer = true（对应 iOS）。
            val current = ensureSettings()
            repository.upsertSettings(
                current.copy(
                    emergencyContactName = null,
                    emergencyContactPhone = null,
                    doctorNote = null,
                    hasAcceptedDisclaimer = true,
                    updatedAt = Instant.now()
                )
            )
            // 同步清空草稿，UI 立即反映（对应 iOS 把 @State 置空）。
            _draft.update {
                it.copy(emergencyContactName = "", emergencyContactPhone = "", doctorNote = "")
            }
        }
    }

    // ---- 导出全部数据为 JSON：一次性读取各记录后交给 JSONExportService，再返回分享 Intent ----
    // 对应 iOS ShareLink(item: exportText)。文本组装放在 IO 上，避免阻塞主线程。
    suspend fun buildExportShareIntent(): Intent {
        val text = JSONExportService.export(
            checkIns = repository.getCheckIns(),
            episodes = repository.getEpisodes(),
            medications = repository.getMedications(),
            frictions = repository.getFrictions(),
            sleepSessions = repository.getSleepSessions(),
            settings = repository.getSettings()
        )
        return fileExportService.shareText(text)
    }

    // 无设置时插入一条默认 AppSettings 并返回（对应 iOS ensureSettings）。
    private suspend fun ensureSettings(): AppSettings {
        val current = repository.getSettings()
        if (current != null) return current
        val created = AppSettings(hasAcceptedDisclaimer = true)
        repository.upsertSettings(created)
        return created
    }

    // 紧急信息草稿载体。
    private data class EmergencyDraft(
        val emergencyContactName: String = "",
        val emergencyContactPhone: String = "",
        val doctorNote: String = "",
        val isAppLockEnabled: Boolean = false
    )

    // 迁移恢复信息载体。
    private data class RecoveryInfo(
        val didRecover: Boolean = false,
        val storePath: String? = null
    )
}

// 去空白后为空则返回 null，对应 iOS String.trimmedOrNil。
private fun String.trimmedOrNull(): String? = trim().ifEmpty { null }
