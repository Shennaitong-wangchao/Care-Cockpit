package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant

// 去重键：逐字段对应 iOS BackupImportService.swift 里的各 *DedupKey 结构。
// 关键点：数组字段都先 .sorted() 再比较（与 iOS 一致），保证顺序无关的内容相等判定。
// data class 自带 equals/hashCode，等价 iOS 的 Hashable 合成。

internal data class DailyCheckInDedupKey(
    val date: Instant,
    val moodScore: Int,
    val anxietyScore: Int,
    val energyScore: Int,
    val sleepHours: Double,
    val sleepQuality: Int,
    val bodyStatus: String?,
    val startupDifficulty: Int,
    val note: String
) {
    constructor(m: DailyCheckIn) : this(
        m.date, m.moodScore, m.anxietyScore, m.energyScore, m.sleepHours,
        m.sleepQuality, m.bodyStatus, m.startupDifficulty, m.note
    )

    constructor(d: DailyCheckInBackupDTO) : this(
        d.date, d.moodScore, d.anxietyScore, d.energyScore, d.sleepHours,
        d.sleepQuality, d.bodyStatus, d.startupDifficulty, d.note
    )
}

internal data class AnxietyEpisodeDedupKey(
    val startTime: Instant,
    val intensity: Int,
    val symptoms: List<String>,
    val triggers: List<String>,
    val medicationTaken: Boolean,
    val note: String
) {
    constructor(m: AnxietyEpisode) : this(
        m.startTime, m.intensity, m.symptoms.sorted(), m.triggers.sorted(), m.medicationTaken, m.note
    )

    constructor(d: AnxietyEpisodeBackupDTO) : this(
        d.startTime, d.intensity, d.symptoms.sorted(), d.triggers.sorted(), d.medicationTaken, d.note
    )
}

internal data class MedicationLogDedupKey(
    val time: Instant,
    val medicineName: String,
    val doseText: String,
    val reason: String,
    val sedationLevel: Int,
    val sideEffects: List<String>,
    val note: String
) {
    constructor(m: MedicationLog) : this(
        m.time, m.medicineName, m.doseText, m.reason, m.sedationLevel, m.sideEffects.sorted(), m.note
    )

    constructor(d: MedicationLogBackupDTO) : this(
        d.time, d.medicineName, d.doseText, d.reason, d.sedationLevel, d.sideEffects.sorted(), d.note
    )
}

internal data class StudyFrictionLogDedupKey(
    val time: Instant,
    val subject: String?,
    val plannedTask: String,
    val frictionTypes: List<String>,
    val minimumNextStep: String,
    val completedMinimumStep: Boolean,
    val note: String
) {
    constructor(m: StudyFrictionLog) : this(
        m.time, m.subject, m.plannedTask, m.frictionTypes.sorted(), m.minimumNextStep, m.completedMinimumStep, m.note
    )

    constructor(d: StudyFrictionLogBackupDTO) : this(
        d.time, d.subject, d.plannedTask, d.frictionTypes.sorted(), d.minimumNextStep, d.completedMinimumStep, d.note
    )
}

internal data class SleepSessionDedupKey(
    val startTime: Instant,
    val endTime: Instant?,
    val sleepType: String,
    val sleepQuality: Int,
    val wakeEnergy: Int,
    val wakeMood: Int,
    val preSleepState: List<String>,
    val afterWakeState: List<String>,
    val relatedMedication: Boolean,
    val relatedAnxiety: Boolean,
    val relatedIllness: Boolean,
    val note: String
) {
    constructor(m: SleepSession) : this(
        m.startTime, m.endTime, m.sleepType, m.sleepQuality, m.wakeEnergy, m.wakeMood,
        m.preSleepState.sorted(), m.afterWakeState.sorted(),
        m.relatedMedication, m.relatedAnxiety, m.relatedIllness, m.note
    )

    constructor(d: SleepSessionBackupDTO) : this(
        d.startTime, d.endTime, d.sleepType, d.sleepQuality, d.wakeEnergy, d.wakeMood,
        d.preSleepState.sorted(), d.afterWakeState.sorted(),
        d.relatedMedication, d.relatedAnxiety, d.relatedIllness, d.note
    )
}

internal data class MedicationItemDedupKey(
    val name: String,
    val currentDose: String,
    val note: String,
    val isArchived: Boolean
) {
    constructor(m: MedicationItem) : this(m.name, m.currentDose, m.note, m.isArchived)
    constructor(d: MedicationItemBackupDTO) : this(d.name, d.currentDose, d.note, d.isArchived)
}
