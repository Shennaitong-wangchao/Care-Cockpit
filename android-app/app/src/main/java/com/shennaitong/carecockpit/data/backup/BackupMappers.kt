package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.DoseChange
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.ExportAudience
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RedactionLevel
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.SleepSource
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog

// Domain ↔ Backup DTO 双向映射。对应 iOS 各 BackupDTO 的 `init(_ model:)` 与 BackupImportService 里的 `.model` 扩展。
object BackupMappers {

    fun toDTO(m: DailyCheckIn) = DailyCheckInBackupDTO(
        m.id, m.date, m.moodScore, m.anxietyScore, m.energyScore, m.sleepHours,
        m.sleepQuality, m.bodyStatus, m.startupDifficulty, m.note, m.tags, m.createdAt, m.updatedAt
    )

    fun toDTO(m: AnxietyEpisode) = AnxietyEpisodeBackupDTO(
        m.id, m.startTime, m.endTime, m.intensity, m.symptoms, m.triggers,
        m.copingActions, m.medicationTaken, m.note, m.tags, m.createdAt, m.updatedAt
    )

    fun toDTO(m: MedicationLog) = MedicationLogBackupDTO(
        m.id, m.time, m.medicineName, m.doseText, m.reason, m.effectOnsetMinutes,
        m.sedationLevel, m.sedationDurationHours, m.sideEffects, m.note, m.tags, m.createdAt, m.updatedAt
    )

    fun toDTO(m: StudyFrictionLog) = StudyFrictionLogBackupDTO(
        m.id, m.time, m.subject, m.plannedTask, m.frictionTypes, m.minimumNextStep,
        m.completedMinimumStep, m.note, m.createdAt, m.updatedAt
    )

    // 对应 iOS：durationMinutes 取 effectiveDurationMinutes（带计算的时长）。source 用枚举名字符串。
    fun toDTO(m: SleepSession) = SleepSessionBackupDTO(
        m.id, m.startTime, m.endTime, m.effectiveDurationMinutes, m.sleepType, m.sleepQuality,
        m.wakeEnergy, m.wakeMood, m.preSleepState, m.afterWakeState, m.relatedMedication,
        m.relatedAnxiety, m.relatedIllness, m.note, m.isSampleData,
        m.source.rawValue, m.externalId, m.importedAt, m.createdAt, m.updatedAt
    )

    fun toDTO(m: AppSettings) = AppSettingsBackupDTO(
        m.emergencyContactName, m.emergencyContactPhone, m.doctorNote, m.hasAcceptedDisclaimer,
        m.isAppLockEnabled == true, m.healthDataConsent, m.featureFlags, m.createdAt, m.updatedAt
    )

    fun toDTO(m: MedicationItem) = MedicationItemBackupDTO(
        m.id, m.name, m.currentDose, m.note, m.isArchived, m.sortOrder, m.createdAt, m.updatedAt,
        m.sortedDoseHistory.map { DoseChangeBackupDTO(it.id, it.dose, it.changedAt) }
    )

    // DTO → Domain（导入用）。
    fun toModel(d: DailyCheckInBackupDTO) = DailyCheckIn(
        d.id, d.date, d.moodScore, d.anxietyScore, d.energyScore, d.sleepHours,
        d.sleepQuality, d.bodyStatus, d.startupDifficulty, d.note, d.tags, d.createdAt,
        // iOS：updatedAt ?? createdAt。
        d.updatedAt ?: d.createdAt
    )

    fun toModel(d: AnxietyEpisodeBackupDTO) = AnxietyEpisode(
        d.id, d.startTime, d.endTime, d.intensity, d.symptoms, d.triggers,
        d.copingActions, d.medicationTaken, d.note, d.tags, d.createdAt, d.updatedAt
    )

    fun toModel(d: MedicationLogBackupDTO) = MedicationLog(
        d.id, d.time, d.medicineName, d.doseText, d.reason, d.effectOnsetMinutes,
        d.sedationLevel, d.sedationDurationHours, d.sideEffects, d.note, d.tags, d.createdAt, d.updatedAt
    )

    fun toModel(d: StudyFrictionLogBackupDTO) = StudyFrictionLog(
        d.id, d.time, d.subject, d.plannedTask, d.frictionTypes, d.minimumNextStep,
        d.completedMinimumStep, d.note, d.createdAt, d.updatedAt
    )

    fun toModel(d: SleepSessionBackupDTO) = SleepSession(
        d.id, d.startTime, d.endTime, d.durationMinutes, d.sleepType, d.sleepQuality,
        d.wakeEnergy, d.wakeMood, d.preSleepState, d.afterWakeState, d.relatedMedication,
        d.relatedAnxiety, d.relatedIllness, d.note, d.isSampleData,
        // source 解码未知值回退 manual。
        SleepSource.decode(d.source), d.externalId, d.importedAt, d.createdAt, d.updatedAt
    )

    fun toModel(d: MedicationItemBackupDTO) = MedicationItem(
        d.id, d.name, d.currentDose, d.note, d.isArchived, d.sortOrder, d.createdAt, d.updatedAt,
        d.doseChanges.map { DoseChange(it.id, it.dose, it.changedAt, d.id) }
    )

    // ---- Wave 3 新模型映射（D5 / D6 / C4）----

    fun toDTO(m: SafetyCard) = SafetyCardBackupDTO(
        m.id, m.title, m.content, m.triggerTags, m.sortOrder, m.createdAt, m.updatedAt
    )

    fun toDTO(m: EmergencyInfoCard) = EmergencyInfoCardBackupDTO(
        m.id, m.medicalHistory, m.allergies, m.currentMedications,
        m.emergencyContactName, m.emergencyContactPhone, m.updatedAt
    )

    // audience/redactionLevel 用枚举名字符串，双端对齐。
    fun toDTO(m: ExportProfile) = ExportProfileBackupDTO(
        m.id, m.audience.rawValue, m.redactionLevel.rawValue, m.includedDataTypes, m.createdAt
    )

    fun toModel(d: SafetyCardBackupDTO) = SafetyCard(
        d.id, d.title, d.content, d.triggerTags, d.sortOrder, d.createdAt, d.updatedAt
    )

    fun toModel(d: EmergencyInfoCardBackupDTO) = EmergencyInfoCard(
        d.id, d.medicalHistory, d.allergies, d.currentMedications,
        d.emergencyContactName, d.emergencyContactPhone, d.updatedAt
    )

    // audience/redactionLevel 解码未知值各自回退（myself / standard）。
    fun toModel(d: ExportProfileBackupDTO) = ExportProfile(
        d.id, ExportAudience.decode(d.audience), RedactionLevel.decode(d.redactionLevel),
        d.includedDataTypes, d.createdAt
    )
}
