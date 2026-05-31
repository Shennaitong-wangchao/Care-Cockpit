package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.sampledata.SampleDataService
import java.time.Instant

enum class BackupImportMode { MERGE, REPLACE }

// 对应 iOS BackupImportError。文案与 iOS 完全一致。
sealed class BackupImportError(val errorDescription: String) : Exception(errorDescription) {
    data object InvalidAppName : BackupImportError("这不是 Care Cockpit 的备份文件。")
    data class UnsupportedVersion(val version: Int) : BackupImportError("备份版本 $version 暂不支持。")
    data object DuplicateRecordIDs : BackupImportError("备份文件里有重复记录，确认一下文件来源再试。")
    data object CorruptFile : BackupImportError("文件损坏或格式错误。")
    data object NoImportableContent : BackupImportError("备份文件里没有可以导入的记录。")
}

// 对应 iOS BackupImportPreflight。
data class BackupImportPreflight(
    val metadata: BackupMetadata,
    val recordCounts: BackupRecordCounts,
    val hasSettings: Boolean,
    val hasSampleData: Boolean,
    val isUnsupportedVersion: Boolean,
    val duplicateDailyCheckIns: Int,
    val duplicateAnxietyEpisodes: Int,
    val duplicateMedicationLogs: Int,
    val duplicateStudyFrictionLogs: Int,
    val duplicateSleepSessions: Int,
    val duplicateMedicationItems: Int
) {
    val totalPotentialDuplicates: Int
        get() = duplicateDailyCheckIns + duplicateAnxietyEpisodes + duplicateMedicationLogs +
            duplicateStudyFrictionLogs + duplicateSleepSessions + duplicateMedicationItems
}

// 导入 apply 的结果：去重后真正要写入的记录 + 设置变更。由调用方（Repository）落库。
// 这样把「纯计算去重」与「平台 IO」分离，对应 iOS apply 里 modelContext.insert 的部分改由 Repo 执行。
data class BackupApplyResult(
    val mode: BackupImportMode,
    val checkInsToInsert: List<DailyCheckIn>,
    val episodesToInsert: List<AnxietyEpisode>,
    val medicationsToInsert: List<MedicationLog>,
    val frictionsToInsert: List<StudyFrictionLog>,
    val sleepSessionsToInsert: List<SleepSession>,
    val medicationItemsToInsert: List<MedicationItem>,
    // v6 新模型：去重后真正要写入的 D5/D6/C4 数据（merge 按 id 跳过已存在）。
    val safetyCardsToInsert: List<SafetyCard>,
    val emergencyInfoCardsToInsert: List<EmergencyInfoCard>,
    val exportProfilesToInsert: List<ExportProfile>,
    val appSettings: AppSettingsBackupDTO?,
    val safetyPlan: SafetyPlanImport?,
    val reminderSettings: ReminderSettingsImport?
)

// 包装：仅当备份含对应设置时才返回，供调用方决定是否覆盖 DataStore。
data class SafetyPlanImport(val dto: com.shennaitong.carecockpit.domain.model.SafetyPlanDTO)
data class ReminderSettingsImport(val dto: com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO)
