package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import kotlinx.serialization.Serializable
import java.time.Instant

// 对应 iOS DTO/BackupDTO.swift 的 CareCockpitBackupDTO。
// iOS 顶层保留 v0.2 扁平字段以兼容旧文件，同时带 metadata；这里同构。
// 反序列化容错（旧文件无 sleepSessions/medicationItems/metadata）靠各字段默认值实现，对应 iOS decodeIfPresent。
@Serializable
data class CareCockpitBackupDTO(
    val appName: String = AppConstants.APP_NAME,
    val backupVersion: Int = AppConstants.BACKUP_VERSION,
    @Serializable(with = InstantIso8601Serializer::class) val exportedAt: Instant = Instant.now(),
    val appBuildVersion: String? = null,
    val schemaVersion: Int? = null,
    val deviceName: String? = null,
    val recordCounts: BackupRecordCounts? = null,
    val checksum: String? = null,
    val metadata: BackupMetadata? = null,
    val dailyCheckIns: List<DailyCheckInBackupDTO> = emptyList(),
    val anxietyEpisodes: List<AnxietyEpisodeBackupDTO> = emptyList(),
    val medicationLogs: List<MedicationLogBackupDTO> = emptyList(),
    val studyFrictionLogs: List<StudyFrictionLogBackupDTO> = emptyList(),
    val sleepSessions: List<SleepSessionBackupDTO> = emptyList(),
    val medicationItems: List<MedicationItemBackupDTO> = emptyList(),
    val appSettings: AppSettingsBackupDTO? = null,
    val safetyPlan: SafetyPlanDTO? = null,
    val reminderSettings: ReminderSettingsDTO? = null,
    // v6 新增：D5 安全卡片 / D6 离线急救信息卡 / C4 导出档案。缺失即取空数组（兼容 v1–v5 旧备份）。
    val safetyCards: List<SafetyCardBackupDTO> = emptyList(),
    val emergencyInfoCards: List<EmergencyInfoCardBackupDTO> = emptyList(),
    val exportProfiles: List<ExportProfileBackupDTO> = emptyList()
) {
    val totalRecordCount: Int
        get() = dailyCheckIns.size + anxietyEpisodes.size + medicationLogs.size +
            studyFrictionLogs.size + sleepSessions.size + medicationItems.size

    // 旧文件可能没有 metadata，这里按顶层字段兜底重建（对应 iOS effectiveMetadata）。
    val effectiveMetadata: BackupMetadata
        get() = metadata ?: BackupMetadata(
            appName = appName,
            backupVersion = backupVersion,
            exportedAt = exportedAt,
            appBuildVersion = appBuildVersion,
            schemaVersion = schemaVersion ?: AppConstants.SCHEMA_VERSION,
            deviceName = deviceName,
            recordCounts = recordCounts ?: BackupRecordCounts(
                dailyCheckIns = dailyCheckIns.size,
                anxietyEpisodes = anxietyEpisodes.size,
                medicationLogs = medicationLogs.size,
                studyFrictionLogs = studyFrictionLogs.size,
                sleepSessions = sleepSessions.size,
                medicationItems = medicationItems.size
            ),
            checksum = checksum
        )

    val hasImportableSettings: Boolean
        get() = appSettings != null || safetyPlan != null || reminderSettings != null ||
            safetyCards.isNotEmpty() || emergencyInfoCards.isNotEmpty() || exportProfiles.isNotEmpty()

    companion object {
        const val CURRENT_VERSION = AppConstants.BACKUP_VERSION

        // 对应 iOS init(...)：根据记录算出 recordCounts 与 metadata 后构造。
        fun create(
            appName: String = AppConstants.APP_NAME,
            backupVersion: Int = CURRENT_VERSION,
            exportedAt: Instant = Instant.now(),
            appBuildVersion: String? = null,
            schemaVersion: Int = AppConstants.SCHEMA_VERSION,
            deviceName: String? = null,
            checksum: String? = null,
            dailyCheckIns: List<DailyCheckInBackupDTO>,
            anxietyEpisodes: List<AnxietyEpisodeBackupDTO>,
            medicationLogs: List<MedicationLogBackupDTO>,
            studyFrictionLogs: List<StudyFrictionLogBackupDTO>,
            sleepSessions: List<SleepSessionBackupDTO> = emptyList(),
            medicationItems: List<MedicationItemBackupDTO> = emptyList(),
            appSettings: AppSettingsBackupDTO?,
            safetyPlan: SafetyPlanDTO? = null,
            reminderSettings: ReminderSettingsDTO? = null,
            safetyCards: List<SafetyCardBackupDTO> = emptyList(),
            emergencyInfoCards: List<EmergencyInfoCardBackupDTO> = emptyList(),
            exportProfiles: List<ExportProfileBackupDTO> = emptyList()
        ): CareCockpitBackupDTO {
            val counts = BackupRecordCounts(
                dailyCheckIns = dailyCheckIns.size,
                anxietyEpisodes = anxietyEpisodes.size,
                medicationLogs = medicationLogs.size,
                studyFrictionLogs = studyFrictionLogs.size,
                sleepSessions = sleepSessions.size,
                medicationItems = medicationItems.size
            )
            return CareCockpitBackupDTO(
                appName = appName,
                backupVersion = backupVersion,
                exportedAt = exportedAt,
                appBuildVersion = appBuildVersion,
                schemaVersion = schemaVersion,
                deviceName = deviceName,
                recordCounts = counts,
                checksum = checksum,
                metadata = BackupMetadata(
                    appName = appName,
                    backupVersion = backupVersion,
                    exportedAt = exportedAt,
                    appBuildVersion = appBuildVersion,
                    schemaVersion = schemaVersion,
                    deviceName = deviceName,
                    recordCounts = counts,
                    checksum = checksum
                ),
                dailyCheckIns = dailyCheckIns,
                anxietyEpisodes = anxietyEpisodes,
                medicationLogs = medicationLogs,
                studyFrictionLogs = studyFrictionLogs,
                sleepSessions = sleepSessions,
                medicationItems = medicationItems,
                appSettings = appSettings,
                safetyPlan = safetyPlan,
                reminderSettings = reminderSettings,
                safetyCards = safetyCards,
                emergencyInfoCards = emergencyInfoCards,
                exportProfiles = exportProfiles
            )
        }
    }
}
