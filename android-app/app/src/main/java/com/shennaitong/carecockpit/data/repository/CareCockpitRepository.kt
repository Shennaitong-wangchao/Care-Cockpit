package com.shennaitong.carecockpit.data.repository

import com.shennaitong.carecockpit.data.backup.BackupApplyResult
import com.shennaitong.carecockpit.data.backup.BackupImportMode
import com.shennaitong.carecockpit.data.local.dao.AnxietyEpisodeDao
import com.shennaitong.carecockpit.data.local.dao.AppSettingsDao
import com.shennaitong.carecockpit.data.local.dao.DailyCheckInDao
import com.shennaitong.carecockpit.data.local.dao.EmergencyInfoCardDao
import com.shennaitong.carecockpit.data.local.dao.ExportProfileDao
import com.shennaitong.carecockpit.data.local.dao.MedicationItemDao
import com.shennaitong.carecockpit.data.local.dao.MedicationLogDao
import com.shennaitong.carecockpit.data.local.dao.SafetyCardDao
import com.shennaitong.carecockpit.data.local.dao.SleepSessionDao
import com.shennaitong.carecockpit.data.local.dao.StudyFrictionLogDao
import com.shennaitong.carecockpit.data.local.toDomain
import com.shennaitong.carecockpit.data.local.toEntity
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.sampledata.SampleDataService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

// 统一数据入口。对应 iOS 里 SwiftUI View 用 @Query 读 + modelContext 写的能力，
// 这里收敛成一个 Repository：observeXxx 暴露领域模型 Flow，写操作 suspend。
@Singleton
class CareCockpitRepository @Inject constructor(
    private val checkInDao: DailyCheckInDao,
    private val episodeDao: AnxietyEpisodeDao,
    private val medicationDao: MedicationLogDao,
    private val frictionDao: StudyFrictionLogDao,
    private val sleepDao: SleepSessionDao,
    private val settingsDao: AppSettingsDao,
    private val medicationItemDao: MedicationItemDao,
    private val safetyCardDao: SafetyCardDao,
    private val emergencyInfoCardDao: EmergencyInfoCardDao,
    private val exportProfileDao: ExportProfileDao
) {
    // ---- 观察流（对应 @Query 实时刷新）----
    val checkIns: Flow<List<DailyCheckIn>> = checkInDao.observeAll().map { it.map { e -> e.toDomain() } }
    val episodes: Flow<List<AnxietyEpisode>> = episodeDao.observeAll().map { it.map { e -> e.toDomain() } }
    val medications: Flow<List<MedicationLog>> = medicationDao.observeAll().map { it.map { e -> e.toDomain() } }
    val frictions: Flow<List<StudyFrictionLog>> = frictionDao.observeAll().map { it.map { e -> e.toDomain() } }
    val sleepSessions: Flow<List<SleepSession>> = sleepDao.observeAll().map { it.map { e -> e.toDomain() } }
    val settings: Flow<AppSettings?> = settingsDao.observeSettings().map { it?.toDomain() }
    val medicationItems: Flow<List<MedicationItem>> =
        medicationItemDao.observeAllWithDoses().map { list -> list.map { it.toDomain() } }
    // Wave 3 新模型观察流（D5 / D6 / C4）。
    val safetyCards: Flow<List<SafetyCard>> = safetyCardDao.observeAll().map { it.map { e -> e.toDomain() } }
    val emergencyInfoCards: Flow<List<EmergencyInfoCard>> =
        emergencyInfoCardDao.observeAll().map { it.map { e -> e.toDomain() } }
    val exportProfiles: Flow<List<ExportProfile>> = exportProfileDao.observeAll().map { it.map { e -> e.toDomain() } }

    // ---- 一次性读取（导出/聚合用）----
    suspend fun getCheckIns() = checkInDao.getAll().map { it.toDomain() }
    suspend fun getEpisodes() = episodeDao.getAll().map { it.toDomain() }
    suspend fun getMedications() = medicationDao.getAll().map { it.toDomain() }
    suspend fun getFrictions() = frictionDao.getAll().map { it.toDomain() }
    suspend fun getSleepSessions() = sleepDao.getAll().map { it.toDomain() }
    suspend fun getMedicationItems() = medicationItemDao.getAllWithDoses().map { it.toDomain() }
    suspend fun getSettings(): AppSettings? = settingsDao.getAll().firstOrNull()?.toDomain()
    suspend fun getSafetyCards() = safetyCardDao.getAll().map { it.toDomain() }
    suspend fun getEmergencyInfoCards() = emergencyInfoCardDao.getAll().map { it.toDomain() }
    suspend fun getExportProfiles() = exportProfileDao.getAll().map { it.toDomain() }

    // ---- 写操作（upsert 兼顾新增与编辑，对应 SwiftData insert + 字段改写后 save）----
    suspend fun upsert(checkIn: DailyCheckIn) = checkInDao.upsert(checkIn.toEntity())
    suspend fun delete(checkIn: DailyCheckIn) = checkInDao.delete(checkIn.toEntity())

    suspend fun upsert(episode: AnxietyEpisode) = episodeDao.upsert(episode.toEntity())
    suspend fun delete(episode: AnxietyEpisode) = episodeDao.delete(episode.toEntity())

    suspend fun upsert(medication: MedicationLog) = medicationDao.upsert(medication.toEntity())
    suspend fun delete(medication: MedicationLog) = medicationDao.delete(medication.toEntity())

    suspend fun upsert(friction: StudyFrictionLog) = frictionDao.upsert(friction.toEntity())
    suspend fun delete(friction: StudyFrictionLog) = frictionDao.delete(friction.toEntity())

    suspend fun upsert(sleep: SleepSession) = sleepDao.upsert(sleep.toEntity())
    suspend fun delete(sleep: SleepSession) = sleepDao.delete(sleep.toEntity())

    suspend fun upsertSettings(settings: AppSettings) = settingsDao.upsert(settings.toEntity())

    // ---- Wave 3 新模型写操作（D5 / D6 / C4）----
    suspend fun upsert(card: SafetyCard) = safetyCardDao.upsert(card.toEntity())
    suspend fun delete(card: SafetyCard) = safetyCardDao.delete(card.toEntity())

    suspend fun upsert(card: EmergencyInfoCard) = emergencyInfoCardDao.upsert(card.toEntity())
    suspend fun delete(card: EmergencyInfoCard) = emergencyInfoCardDao.delete(card.toEntity())

    suspend fun upsert(profile: ExportProfile) = exportProfileDao.upsert(profile.toEntity())
    suspend fun delete(profile: ExportProfile) = exportProfileDao.delete(profile.toEntity())

    // ---- 药房菜单 ----
    suspend fun upsertMedicationItem(item: MedicationItem) = medicationItemDao.upsertItem(item.toEntity())
    suspend fun deleteMedicationItem(item: MedicationItem) = medicationItemDao.deleteItem(item.toEntity())

    // 改用量即自动存档（对应 iOS MedicationItem.applyDose）。
    suspend fun applyDose(item: MedicationItem, newDose: String, at: Instant = Instant.now()) =
        medicationItemDao.applyDose(item.toEntity(), newDose, at)

    // ---- 示例数据 ----
    suspend fun insertSampleData(now: Instant = Instant.now()) {
        val data = SampleDataService.makeSampleData(now)
        data.checkIns.forEach { checkInDao.upsert(it.toEntity()) }
        data.episodes.forEach { episodeDao.upsert(it.toEntity()) }
        data.medications.forEach { medicationDao.upsert(it.toEntity()) }
        data.frictions.forEach { frictionDao.upsert(it.toEntity()) }
        data.sleepSessions.forEach { sleepDao.upsert(it.toEntity()) }
    }

    suspend fun deleteSampleData() {
        getCheckIns().filter { SampleDataService.isSample(it) }.forEach { delete(it) }
        getEpisodes().filter { SampleDataService.isSample(it) }.forEach { delete(it) }
        getMedications().filter { SampleDataService.isSample(it) }.forEach { delete(it) }
        getFrictions().filter { SampleDataService.isSample(it) }.forEach { delete(it) }
        getSleepSessions().filter { SampleDataService.isSample(it) }.forEach { delete(it) }
    }

    // ---- 备份导入落库（replace 先清空，再写入去重后的记录）----
    suspend fun applyBackup(result: BackupApplyResult) {
        if (result.mode == BackupImportMode.REPLACE) {
            checkInDao.deleteAll()
            episodeDao.deleteAll()
            medicationDao.deleteAll()
            frictionDao.deleteAll()
            sleepDao.deleteAll()
            medicationItemDao.deleteAllItems()
            // v6 新模型：replace 模式先清空（与 iOS apply replace 删除现有项一致）。
            safetyCardDao.deleteAll()
            emergencyInfoCardDao.deleteAll()
            exportProfileDao.deleteAll()
        }
        result.checkInsToInsert.forEach { checkInDao.upsert(it.toEntity()) }
        result.episodesToInsert.forEach { episodeDao.upsert(it.toEntity()) }
        result.medicationsToInsert.forEach { medicationDao.upsert(it.toEntity()) }
        result.frictionsToInsert.forEach { frictionDao.upsert(it.toEntity()) }
        result.sleepSessionsToInsert.forEach { sleepDao.upsert(it.toEntity()) }
        // 药条目与其用量历史一并写入（DoseChange 外键已带 itemId）。
        result.medicationItemsToInsert.forEach { item ->
            medicationItemDao.upsertItem(item.toEntity())
            item.doseChanges.forEach { medicationItemDao.insertDoseChange(it.toEntity()) }
        }
        // v6 新模型落库（merge 已在 apply 里按 id 去重，这里直接写入）。
        result.safetyCardsToInsert.forEach { safetyCardDao.upsert(it.toEntity()) }
        result.emergencyInfoCardsToInsert.forEach { emergencyInfoCardDao.upsert(it.toEntity()) }
        result.exportProfilesToInsert.forEach { exportProfileDao.upsert(it.toEntity()) }
    }

    // 导入设置（合并到现有单例，对应 iOS apply 末尾的 settings 改写）。
    suspend fun importAppSettings(
        emergencyContactName: String?,
        emergencyContactPhone: String?,
        doctorNote: String?,
        isAppLockEnabled: Boolean
    ) {
        val existing = getSettings()
        val now = Instant.now()
        val merged = (existing ?: AppSettings(hasAcceptedDisclaimer = true)).copy(
            emergencyContactName = emergencyContactName,
            emergencyContactPhone = emergencyContactPhone,
            doctorNote = doctorNote,
            hasAcceptedDisclaimer = true,
            isAppLockEnabled = isAppLockEnabled,
            updatedAt = now
        )
        settingsDao.upsert(merged.toEntity())
    }
}
