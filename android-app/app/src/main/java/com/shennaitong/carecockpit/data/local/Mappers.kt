package com.shennaitong.carecockpit.data.local

import com.shennaitong.carecockpit.data.local.entity.AnxietyEpisodeEntity
import com.shennaitong.carecockpit.data.local.entity.AppSettingsEntity
import com.shennaitong.carecockpit.data.local.entity.DailyCheckInEntity
import com.shennaitong.carecockpit.data.local.entity.DoseChangeEntity
import com.shennaitong.carecockpit.data.local.entity.EmergencyInfoCardEntity
import com.shennaitong.carecockpit.data.local.entity.ExportProfileEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemEntity
import com.shennaitong.carecockpit.data.local.entity.MedicationItemWithDoses
import com.shennaitong.carecockpit.data.local.entity.MedicationLogEntity
import com.shennaitong.carecockpit.data.local.entity.SafetyCardEntity
import com.shennaitong.carecockpit.data.local.entity.SleepSessionEntity
import com.shennaitong.carecockpit.data.local.entity.StudyFrictionLogEntity
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.DoseChange
import com.shennaitong.carecockpit.domain.model.EmergencyInfoCard
import com.shennaitong.carecockpit.domain.model.ExportAudience
import com.shennaitong.carecockpit.domain.model.ExportProfile
import com.shennaitong.carecockpit.domain.model.HealthDataConsentCoding
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.RedactionLevel
import com.shennaitong.carecockpit.domain.model.SafetyCard
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.SleepSource
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog

// Entity ↔ Domain 双向映射。集中在一处，避免散落各 repository。

fun DailyCheckInEntity.toDomain() = DailyCheckIn(
    id, date, moodScore, anxietyScore, energyScore, sleepHours, sleepQuality,
    bodyStatus, startupDifficulty, note, tags, createdAt, updatedAt
)

fun DailyCheckIn.toEntity() = DailyCheckInEntity(
    id, date, moodScore, anxietyScore, energyScore, sleepHours, sleepQuality,
    bodyStatus, startupDifficulty, note, tags, createdAt, updatedAt
)

fun AnxietyEpisodeEntity.toDomain() = AnxietyEpisode(
    id, startTime, endTime, intensity, symptoms, triggers, copingActions,
    medicationTaken, note, tags, createdAt, updatedAt
)

fun AnxietyEpisode.toEntity() = AnxietyEpisodeEntity(
    id, startTime, endTime, intensity, symptoms, triggers, copingActions,
    medicationTaken, note, tags, createdAt, updatedAt
)

fun MedicationLogEntity.toDomain() = MedicationLog(
    id, time, medicineName, doseText, reason, effectOnsetMinutes, sedationLevel,
    sedationDurationHours, sideEffects, note, tags, createdAt, updatedAt
)

fun MedicationLog.toEntity() = MedicationLogEntity(
    id, time, medicineName, doseText, reason, effectOnsetMinutes, sedationLevel,
    sedationDurationHours, sideEffects, note, tags, createdAt, updatedAt
)

fun StudyFrictionLogEntity.toDomain() = StudyFrictionLog(
    id, time, subject, plannedTask, frictionTypes, minimumNextStep,
    completedMinimumStep, note, createdAt, updatedAt
)

fun StudyFrictionLog.toEntity() = StudyFrictionLogEntity(
    id, time, subject, plannedTask, frictionTypes, minimumNextStep,
    completedMinimumStep, note, createdAt, updatedAt
)

fun SleepSessionEntity.toDomain() = SleepSession(
    id, startTime, endTime, durationMinutes, sleepType, sleepQuality, wakeEnergy,
    wakeMood, preSleepState, afterWakeState, relatedMedication, relatedAnxiety,
    relatedIllness, note, isSampleData,
    // source 存枚举名字符串，解码未知值回退 manual。
    SleepSource.decode(source), externalId, importedAt, createdAt, updatedAt
)

// 经 create() 工厂保证 endTime 存在时 durationMinutes 置空的约束。
fun SleepSession.toEntity() = SleepSessionEntity.create(
    id, startTime, endTime, durationMinutes, sleepType, sleepQuality, wakeEnergy,
    wakeMood, preSleepState, afterWakeState, relatedMedication, relatedAnxiety,
    relatedIllness, note, isSampleData,
    source.rawValue, externalId, importedAt, createdAt, updatedAt
)

fun AppSettingsEntity.toDomain() = AppSettings(
    id, emergencyContactName, emergencyContactPhone, doctorNote, hasAcceptedDisclaimer,
    isAppLockEnabled,
    // healthDataConsent 存 JSON 字符串列，解码失败回退全关。
    HealthDataConsentCoding.decode(healthDataConsent), featureFlags, createdAt, updatedAt
)

fun AppSettings.toEntity() = AppSettingsEntity(
    id, emergencyContactName, emergencyContactPhone, doctorNote, hasAcceptedDisclaimer,
    isAppLockEnabled,
    HealthDataConsentCoding.encode(healthDataConsent), featureFlags, createdAt, updatedAt
)

fun DoseChangeEntity.toDomain() = DoseChange(id, dose, changedAt, itemId)
fun DoseChange.toEntity() = DoseChangeEntity(id, dose, changedAt, itemId)

fun MedicationItemEntity.toDomain(doseChanges: List<DoseChange> = emptyList()) = MedicationItem(
    id, name, currentDose, note, isArchived, sortOrder, createdAt, updatedAt, doseChanges
)

fun MedicationItemWithDoses.toDomain() = MedicationItem(
    item.id, item.name, item.currentDose, item.note, item.isArchived, item.sortOrder,
    item.createdAt, item.updatedAt, doseChanges.map { it.toDomain() }
)

fun MedicationItem.toEntity() = MedicationItemEntity(
    id, name, currentDose, note, isArchived, sortOrder, createdAt, updatedAt
)

// ---- Wave 3 新模型映射（D5 / D6 / C4）----

fun SafetyCardEntity.toDomain() = SafetyCard(
    id, title, content, triggerTags, sortOrder, createdAt, updatedAt
)

fun SafetyCard.toEntity() = SafetyCardEntity(
    id, title, content, triggerTags, sortOrder, createdAt, updatedAt
)

fun EmergencyInfoCardEntity.toDomain() = EmergencyInfoCard(
    id, medicalHistory, allergies, currentMedications,
    emergencyContactName, emergencyContactPhone, updatedAt
)

fun EmergencyInfoCard.toEntity() = EmergencyInfoCardEntity(
    id, medicalHistory, allergies, currentMedications,
    emergencyContactName, emergencyContactPhone, updatedAt
)

// audience/redactionLevel 存枚举名字符串，解码未知值各自回退（myself / standard）。
fun ExportProfileEntity.toDomain() = ExportProfile(
    id, ExportAudience.decode(audience), RedactionLevel.decode(redactionLevel), includedDataTypes, createdAt
)

fun ExportProfile.toEntity() = ExportProfileEntity(
    id, audience.rawValue, redactionLevel.rawValue, includedDataTypes, createdAt
)
