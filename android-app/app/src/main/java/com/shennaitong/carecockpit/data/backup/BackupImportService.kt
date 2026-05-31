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
import java.util.UUID

// 对应 iOS Services/Backup/BackupImportService.swift。decode → validate → preflight → apply。
// apply 不直接落库（无 ModelContext），而是产出 BackupApplyResult 交由 Repository 写入，保持纯逻辑可测。
object BackupImportService {

    fun decodeBackup(jsonText: String): CareCockpitBackupDTO {
        val backup = try {
            BackupExportService.json.decodeFromString(CareCockpitBackupDTO.serializer(), jsonText)
        } catch (e: BackupImportError) {
            throw e
        } catch (e: Exception) {
            throw BackupImportError.CorruptFile
        }
        validate(backup)
        return backup
    }

    fun validate(backup: CareCockpitBackupDTO) {
        val metadata = backup.effectiveMetadata
        if (!(backup.appName == AppConstants.APP_NAME || metadata.appName == AppConstants.APP_NAME)) {
            throw BackupImportError.InvalidAppName
        }
        if (metadata.backupVersion > CareCockpitBackupDTO.CURRENT_VERSION) {
            throw BackupImportError.UnsupportedVersion(metadata.backupVersion)
        }
        if (!hasUniqueIDs(backup.dailyCheckIns.map { it.id }) ||
            !hasUniqueIDs(backup.anxietyEpisodes.map { it.id }) ||
            !hasUniqueIDs(backup.medicationLogs.map { it.id }) ||
            !hasUniqueIDs(backup.studyFrictionLogs.map { it.id }) ||
            !hasUniqueIDs(backup.sleepSessions.map { it.id }) ||
            !hasUniqueIDs(backup.medicationItems.map { it.id })
        ) {
            throw BackupImportError.DuplicateRecordIDs
        }
        if (!(backup.totalRecordCount > 0 || backup.hasImportableSettings)) {
            throw BackupImportError.NoImportableContent
        }
    }

    fun preflight(
        backup: CareCockpitBackupDTO,
        existingCheckIns: List<DailyCheckIn> = emptyList(),
        existingEpisodes: List<AnxietyEpisode> = emptyList(),
        existingMedications: List<MedicationLog> = emptyList(),
        existingFrictions: List<StudyFrictionLog> = emptyList(),
        existingSleepSessions: List<SleepSession> = emptyList(),
        existingMedicationItems: List<MedicationItem> = emptyList()
    ): BackupImportPreflight {
        val metadata = backup.effectiveMetadata

        val checkInIds = existingCheckIns.map { it.id }.toSet()
        val checkInKeys = existingCheckIns.map { DailyCheckInDedupKey(it) }.toSet()
        val episodeIds = existingEpisodes.map { it.id }.toSet()
        val episodeKeys = existingEpisodes.map { AnxietyEpisodeDedupKey(it) }.toSet()
        val medIds = existingMedications.map { it.id }.toSet()
        val medKeys = existingMedications.map { MedicationLogDedupKey(it) }.toSet()
        val frictionIds = existingFrictions.map { it.id }.toSet()
        val frictionKeys = existingFrictions.map { StudyFrictionLogDedupKey(it) }.toSet()
        val sleepIds = existingSleepSessions.map { it.id }.toSet()
        val sleepKeys = existingSleepSessions.map { SleepSessionDedupKey(it) }.toSet()
        val itemIds = existingMedicationItems.map { it.id }.toSet()
        val itemKeys = existingMedicationItems.map { MedicationItemDedupKey(it) }.toSet()

        return BackupImportPreflight(
            metadata = metadata,
            recordCounts = metadata.recordCounts,
            hasSettings = backup.hasImportableSettings,
            hasSampleData = containsSampleData(backup),
            isUnsupportedVersion = metadata.backupVersion > CareCockpitBackupDTO.CURRENT_VERSION,
            duplicateDailyCheckIns = backup.dailyCheckIns.count { it.id in checkInIds || DailyCheckInDedupKey(it) in checkInKeys },
            duplicateAnxietyEpisodes = backup.anxietyEpisodes.count { it.id in episodeIds || AnxietyEpisodeDedupKey(it) in episodeKeys },
            duplicateMedicationLogs = backup.medicationLogs.count { it.id in medIds || MedicationLogDedupKey(it) in medKeys },
            duplicateStudyFrictionLogs = backup.studyFrictionLogs.count { it.id in frictionIds || StudyFrictionLogDedupKey(it) in frictionKeys },
            duplicateSleepSessions = backup.sleepSessions.count { it.id in sleepIds || SleepSessionDedupKey(it) in sleepKeys },
            duplicateMedicationItems = backup.medicationItems.count { it.id in itemIds || MedicationItemDedupKey(it) in itemKeys }
        )
    }

    // 计算去重后需要写入的记录。merge 模式按 id 与内容 key 双重去重；replace 模式全量写入（现有由 Repo 先清空）。
    fun apply(
        backup: CareCockpitBackupDTO,
        mode: BackupImportMode,
        existingCheckIns: List<DailyCheckIn>,
        existingEpisodes: List<AnxietyEpisode>,
        existingMedications: List<MedicationLog>,
        existingFrictions: List<StudyFrictionLog>,
        existingSleepSessions: List<SleepSession> = emptyList(),
        existingMedicationItems: List<MedicationItem> = emptyList(),
        existingSafetyCards: List<SafetyCard> = emptyList(),
        existingEmergencyInfoCards: List<EmergencyInfoCard> = emptyList(),
        existingExportProfiles: List<ExportProfile> = emptyList(),
        allowAppLock: Boolean
    ): BackupApplyResult {
        validate(backup)

        val merge = mode == BackupImportMode.MERGE
        val checkInIds = if (merge) existingCheckIns.map { it.id }.toSet() else emptySet()
        val episodeIds = if (merge) existingEpisodes.map { it.id }.toSet() else emptySet()
        val medIds = if (merge) existingMedications.map { it.id }.toSet() else emptySet()
        val frictionIds = if (merge) existingFrictions.map { it.id }.toSet() else emptySet()
        val sleepIds = if (merge) existingSleepSessions.map { it.id }.toSet() else emptySet()
        val itemIds = if (merge) existingMedicationItems.map { it.id }.toSet() else emptySet()
        // v6 新模型 merge 用 ID 去重即可（配置/单例式数据，无内容指纹去重需求），与 iOS 一致。
        val safetyCardIds = if (merge) existingSafetyCards.map { it.id }.toSet() else emptySet()
        val emergencyCardIds = if (merge) existingEmergencyInfoCards.map { it.id }.toSet() else emptySet()
        val exportProfileIds = if (merge) existingExportProfiles.map { it.id }.toSet() else emptySet()
        val checkInKeys = if (merge) existingCheckIns.map { DailyCheckInDedupKey(it) }.toSet() else emptySet()
        val episodeKeys = if (merge) existingEpisodes.map { AnxietyEpisodeDedupKey(it) }.toSet() else emptySet()
        val medKeys = if (merge) existingMedications.map { MedicationLogDedupKey(it) }.toSet() else emptySet()
        val frictionKeys = if (merge) existingFrictions.map { StudyFrictionLogDedupKey(it) }.toSet() else emptySet()
        val sleepKeys = if (merge) existingSleepSessions.map { SleepSessionDedupKey(it) }.toSet() else emptySet()
        val itemKeys = if (merge) existingMedicationItems.map { MedicationItemDedupKey(it) }.toSet() else emptySet()

        val checkIns = backup.dailyCheckIns
            .filter { it.id !in checkInIds && DailyCheckInDedupKey(it) !in checkInKeys }
            .map { BackupMappers.toModel(it) }
        val episodes = backup.anxietyEpisodes
            .filter { it.id !in episodeIds && AnxietyEpisodeDedupKey(it) !in episodeKeys }
            .map { BackupMappers.toModel(it) }
        val medications = backup.medicationLogs
            .filter { it.id !in medIds && MedicationLogDedupKey(it) !in medKeys }
            .map { BackupMappers.toModel(it) }
        val frictions = backup.studyFrictionLogs
            .filter { it.id !in frictionIds && StudyFrictionLogDedupKey(it) !in frictionKeys }
            .map { BackupMappers.toModel(it) }
        val sleeps = backup.sleepSessions
            .filter { it.id !in sleepIds && SleepSessionDedupKey(it) !in sleepKeys }
            .map { BackupMappers.toModel(it) }
        val items = backup.medicationItems
            .filter { it.id !in itemIds && MedicationItemDedupKey(it) !in itemKeys }
            .map { BackupMappers.toModel(it) }

        // v6 新模型：merge 按 id 跳过已存在项，replace 模式由 Repo 先清空再写入。
        val safetyCards = backup.safetyCards
            .filter { it.id !in safetyCardIds }
            .map { BackupMappers.toModel(it) }
        val emergencyInfoCards = backup.emergencyInfoCards
            .filter { it.id !in emergencyCardIds }
            .map { BackupMappers.toModel(it) }
        val exportProfiles = backup.exportProfiles
            .filter { it.id !in exportProfileIds }
            .map { BackupMappers.toModel(it) }

        return BackupApplyResult(
            mode = mode,
            checkInsToInsert = checkIns,
            episodesToInsert = episodes,
            medicationsToInsert = medications,
            frictionsToInsert = frictions,
            sleepSessionsToInsert = sleeps,
            medicationItemsToInsert = items,
            safetyCardsToInsert = safetyCards,
            emergencyInfoCardsToInsert = emergencyInfoCards,
            exportProfilesToInsert = exportProfiles,
            appSettings = backup.appSettings,
            safetyPlan = backup.safetyPlan?.let { SafetyPlanImport(it) },
            reminderSettings = backup.reminderSettings?.let { ReminderSettingsImport(it) }
        )
    }

    private fun hasUniqueIDs(ids: List<UUID>): Boolean = ids.toSet().size == ids.size

    private fun containsSampleData(backup: CareCockpitBackupDTO): Boolean {
        val marker = SampleDataService.MARKER
        return backup.dailyCheckIns.any { it.note.contains(marker) } ||
            backup.anxietyEpisodes.any { it.note.contains(marker) } ||
            backup.medicationLogs.any { it.note.contains(marker) } ||
            backup.studyFrictionLogs.any { it.note.contains(marker) } ||
            backup.sleepSessions.any { (it.isSampleData == true) || it.note.contains(marker) } ||
            backup.medicationItems.any { it.note.contains(marker) }
    }
}
