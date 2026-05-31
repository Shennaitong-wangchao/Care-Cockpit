package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.core.FileDateFormatter
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import kotlinx.serialization.json.Json
import java.time.Instant

// 对应 iOS Services/Backup/BackupExportService.swift。组装完整备份 DTO 并编码为 JSON。
object BackupExportService {

    // iOS：prettyPrinted + sortedKeys + iso8601。kotlinx 不支持键排序，prettyPrint 即可；时间已由序列化器对齐。
    val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = true
    }

    fun makeBackup(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        medicationItems: List<MedicationItem> = emptyList(),
        settings: AppSettings?,
        safetyPlan: SafetyPlanDTO? = null,
        reminderSettings: ReminderSettingsDTO? = null,
        safetyCards: List<SafetyCard> = emptyList(),
        emergencyInfoCards: List<EmergencyInfoCard> = emptyList(),
        exportProfiles: List<ExportProfile> = emptyList(),
        exportedAt: Instant = Instant.now(),
        appBuildVersion: String? = null,
        deviceName: String? = null
    ): CareCockpitBackupDTO = CareCockpitBackupDTO.create(
        exportedAt = exportedAt,
        appBuildVersion = appBuildVersion,
        schemaVersion = AppConstants.SCHEMA_VERSION,
        deviceName = deviceName,
        dailyCheckIns = checkIns.map { BackupMappers.toDTO(it) },
        anxietyEpisodes = episodes.map { BackupMappers.toDTO(it) },
        medicationLogs = medications.map { BackupMappers.toDTO(it) },
        studyFrictionLogs = frictions.map { BackupMappers.toDTO(it) },
        sleepSessions = sleepSessions.map { BackupMappers.toDTO(it) },
        medicationItems = medicationItems.map { BackupMappers.toDTO(it) },
        appSettings = settings?.let { BackupMappers.toDTO(it) },
        safetyPlan = safetyPlan,
        reminderSettings = reminderSettings,
        safetyCards = safetyCards.map { BackupMappers.toDTO(it) },
        emergencyInfoCards = emergencyInfoCards.map { BackupMappers.toDTO(it) },
        exportProfiles = exportProfiles.map { BackupMappers.toDTO(it) }
    )

    fun encode(backup: CareCockpitBackupDTO): String =
        json.encodeToString(CareCockpitBackupDTO.serializer(), backup)

    fun exportText(backup: CareCockpitBackupDTO): String = encode(backup)

    fun fileName(date: Instant): String =
        "CareCockpit_Backup_${FileDateFormatter.fileStamp(date)}.json"
}
