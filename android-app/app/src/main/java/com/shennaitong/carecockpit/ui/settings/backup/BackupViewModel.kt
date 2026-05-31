package com.shennaitong.carecockpit.ui.settings.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shennaitong.carecockpit.data.backup.BackupExportService
import com.shennaitong.carecockpit.data.backup.BackupImportError
import com.shennaitong.carecockpit.data.backup.BackupImportMode
import com.shennaitong.carecockpit.data.backup.BackupImportPreflight
import com.shennaitong.carecockpit.data.backup.BackupImportService
import com.shennaitong.carecockpit.data.backup.CareCockpitBackupDTO
import com.shennaitong.carecockpit.data.preferences.ReminderSettingsStore
import com.shennaitong.carecockpit.data.preferences.SafetyPlanStore
import com.shennaitong.carecockpit.data.repository.CareCockpitRepository
import com.shennaitong.carecockpit.export.FileExportService
import com.shennaitong.carecockpit.reminders.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import javax.inject.Inject

/**
 * 备份/恢复页 ViewModel，对应 iOS BackupRestoreView 里的导出/导入逻辑。
 * 导出：一次性读全量记录 + 设置 + 安全计划 + 提醒设置 → BackupExportService 组装并编码 → 写文件待分享。
 * 导入：读取所选 .json 文本 → decodeBackup/preflight 产出预检 → 用户选 MERGE/REPLACE → apply 去重 →
 *      repository.applyBackup + importAppSettings + SafetyPlanStore/ReminderSettingsStore.save。
 * apply 在 Android 端是纯计算（无 IO），落库统一交给 Repository，保持与 iOS 行为一致。
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: CareCockpitRepository,
    private val fileExportService: FileExportService,
    private val safetyPlanStore: SafetyPlanStore,
    private val reminderSettingsStore: ReminderSettingsStore,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    // 导入预览态：非空时展示导入预检页（对应 iOS pendingBackup + pendingPreflight + showingImportPreview）。
    data class PreviewState(
        val backup: CareCockpitBackupDTO,
        val preflight: BackupImportPreflight
    )

    /** 备份/恢复页 UI 状态。命令式驱动，无需聚合仓库观察流。 */
    data class UiState(
        val backupFile: File? = null,        // 已生成的备份文件（对应 iOS backupFileURL），非空才显示分享按钮
        val statusMessage: String? = null,   // 底部状态文案（对应 iOS statusMessage）
        val errorMessage: String? = null,    // 错误弹窗文案（对应 iOS errorMessage）
        val preview: PreviewState? = null    // 导入预检数据，非空时弹出预览
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // 导出完整备份，对应 iOS exportBackup()。读全量数据 + 设置/安全计划/提醒设置后编码写文件。
    fun exportBackup() {
        viewModelScope.launch {
            try {
                // 一次性读全量记录与设置（对应 iOS 的多个 @Query 与 Store.load）。
                val checkIns = repository.getCheckIns()
                val episodes = repository.getEpisodes()
                val medications = repository.getMedications()
                val frictions = repository.getFrictions()
                val sleepSessions = repository.getSleepSessions()
                val medicationItems = repository.getMedicationItems()
                val settings = repository.getSettings()
                val safetyPlan = safetyPlanStore.load()
                val reminderSettings = reminderSettingsStore.load()
                // v6 新模型：D5 安全卡片 / D6 离线急救信息卡 / C4 导出档案。
                val safetyCards = repository.getSafetyCards()
                val emergencyInfoCards = repository.getEmergencyInfoCards()
                val exportProfiles = repository.getExportProfiles()

                val backup = BackupExportService.makeBackup(
                    checkIns = checkIns,
                    episodes = episodes,
                    medications = medications,
                    frictions = frictions,
                    sleepSessions = sleepSessions,
                    medicationItems = medicationItems,
                    settings = settings,
                    safetyPlan = safetyPlan,
                    reminderSettings = reminderSettings,
                    safetyCards = safetyCards,
                    emergencyInfoCards = emergencyInfoCards,
                    exportProfiles = exportProfiles
                )
                // 编码 + 写文件放到 IO 线程（对应 iOS writeBackupFile）。
                val file = withContext(Dispatchers.IO) {
                    val json = BackupExportService.encode(backup)
                    fileExportService.writeTextFile(BackupExportService.fileName(Instant.now()), json)
                }
                _uiState.update {
                    it.copy(backupFile = file, statusMessage = "备份已经生成，可以分享了。")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "导出失败了：${e.localizedMessage ?: e.toString()}")
                }
            }
        }
    }

    // 分享备份文件，对应 iOS ShareLink(item: backupFileURL)。无文件时返回 null。
    fun buildShareBackupIntent(): Intent? =
        _uiState.value.backupFile?.let { fileExportService.shareIntent(it, "application/json") }

    // 读取所选 .json 并做预检，对应 iOS handleImportResult()。成功后填充 preview 弹出预览页。
    fun loadBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                // 读文本放到 IO 线程；GetContent 授予的临时读权限在此期间有效。
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                } ?: throw BackupImportError.CorruptFile

                val backup = BackupImportService.decodeBackup(text)
                // 用现有记录做去重预检（对应 iOS preflight 的 existing* 入参）。
                val preflight = BackupImportService.preflight(
                    backup = backup,
                    existingCheckIns = repository.getCheckIns(),
                    existingEpisodes = repository.getEpisodes(),
                    existingMedications = repository.getMedications(),
                    existingFrictions = repository.getFrictions(),
                    existingSleepSessions = repository.getSleepSessions(),
                    existingMedicationItems = repository.getMedicationItems()
                )
                _uiState.update { it.copy(preview = PreviewState(backup, preflight)) }
            } catch (e: BackupImportError) {
                // BackupImportError 自带中文 errorDescription，直接用（对应 iOS error.localizedDescription）。
                _uiState.update { it.copy(errorMessage = "导入失败了：${e.errorDescription}") }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "导入失败了：${e.localizedMessage ?: e.toString()}")
                }
            }
        }
    }

    // 执行导入，对应 iOS applyBackup(_:mode:)。allowAppLock 由调用方按设备能力传入（iOS 用 canUseDeviceAuthentication）。
    fun applyBackup(mode: BackupImportMode, allowAppLock: Boolean) {
        val preview = _uiState.value.preview ?: return
        viewModelScope.launch {
            try {
                // apply 是纯计算：算出去重后真正要写入的记录与设置变更。
                val result = BackupImportService.apply(
                    backup = preview.backup,
                    mode = mode,
                    existingCheckIns = repository.getCheckIns(),
                    existingEpisodes = repository.getEpisodes(),
                    existingMedications = repository.getMedications(),
                    existingFrictions = repository.getFrictions(),
                    existingSleepSessions = repository.getSleepSessions(),
                    existingMedicationItems = repository.getMedicationItems(),
                    existingSafetyCards = repository.getSafetyCards(),
                    existingEmergencyInfoCards = repository.getEmergencyInfoCards(),
                    existingExportProfiles = repository.getExportProfiles(),
                    allowAppLock = allowAppLock
                )
                // 记录落库（replace 模式由 Repository 先清空再写）。
                repository.applyBackup(result)
                // 设置：仅当备份含 appSettings 时合并；应用锁开关受设备能力 allowAppLock 限制。
                result.appSettings?.let { s ->
                    repository.importAppSettings(
                        emergencyContactName = s.emergencyContactName,
                        emergencyContactPhone = s.emergencyContactPhone,
                        doctorNote = s.doctorNote,
                        isAppLockEnabled = s.isAppLockEnabled && allowAppLock
                    )
                }
                // 安全计划：仅当备份含对应数据时覆盖 DataStore（对应 iOS saveSafetyPlan）。
                result.safetyPlan?.let { safetyPlanStore.save(it.dto) }
                // 提醒设置：保存后重排闹钟，让导入的提醒立即生效（对应 iOS saveReminderSettings）。
                result.reminderSettings?.let {
                    reminderSettingsStore.save(it.dto)
                    reminderScheduler.reschedule(it.dto)
                }

                _uiState.update {
                    it.copy(
                        preview = null,
                        statusMessage = if (mode == BackupImportMode.MERGE) "合并导入完成了。" else "替换导入完成了。"
                    )
                }
            } catch (e: BackupImportError) {
                _uiState.update { it.copy(preview = null, errorMessage = "导入失败：${e.errorDescription}") }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(preview = null, errorMessage = "导入失败：${e.localizedMessage ?: e.toString()}")
                }
            }
        }
    }

    // 取消导入预览，对应 iOS sheet 的取消/关闭。
    fun dismissPreview() {
        _uiState.update { it.copy(preview = null) }
    }

    // 关闭错误弹窗，对应 iOS alert 的 isPresented 复位。
    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
