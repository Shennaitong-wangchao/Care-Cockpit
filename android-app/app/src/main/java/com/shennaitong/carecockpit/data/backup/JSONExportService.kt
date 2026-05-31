package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.AppSettings
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

// 对应 iOS Services/Export/JSONExportService.swift。导出非备份用途的明文 JSON（含隐私声明），prettyPrinted + sortedKeys。
object JSONExportService {

    // sortedKeys 对应：kotlinx 的 prettyPrint 不排序键，这里开 prettyPrint，键顺序由 data class 字段声明顺序决定。
    private val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        explicitNulls = true
    }

    @Serializable
    private data class ExportDailyCheckIn(
        @Serializable(with = UuidStringSerializer::class) val id: UUID,
        @Serializable(with = InstantIso8601Serializer::class) val date: Instant,
        val moodScore: Int, val anxietyScore: Int, val energyScore: Int,
        val sleepHours: Double, val sleepQuality: Int, val bodyStatus: String?,
        val startupDifficulty: Int, val note: String,
        @Serializable(with = InstantIso8601Serializer::class) val createdAt: Instant,
        @Serializable(with = InstantIso8601Serializer::class) val updatedAt: Instant?
    )

    @Serializable
    private data class ExportPayload(
        @Serializable(with = InstantIso8601Serializer::class) val exportedAt: Instant,
        val appName: String,
        val privacyNote: String,
        val dailyCheckIns: List<ExportDailyCheckIn>,
        val anxietyEpisodes: List<AnxietyEpisodeBackupDTO>,
        val medicationLogs: List<MedicationLogBackupDTO>,
        val studyFrictionLogs: List<StudyFrictionLogBackupDTO>,
        val sleepSessions: List<SleepSessionBackupDTO>,
        val settings: AppSettingsBackupDTO?
    )

    fun export(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        settings: AppSettings?
    ): String {
        val payload = ExportPayload(
            exportedAt = Instant.now(),
            appName = AppConstants.APP_NAME,
            privacyNote = AppConstants.PRIVACY_NOTE,
            dailyCheckIns = checkIns.map {
                ExportDailyCheckIn(
                    it.id, it.date, it.moodScore, it.anxietyScore, it.energyScore,
                    it.sleepHours, it.sleepQuality, it.bodyStatus, it.startupDifficulty,
                    it.note, it.createdAt, it.updatedAt
                )
            },
            anxietyEpisodes = episodes.map { BackupMappers.toDTO(it) },
            medicationLogs = medications.map { BackupMappers.toDTO(it) },
            studyFrictionLogs = frictions.map { BackupMappers.toDTO(it) },
            sleepSessions = sleepSessions.map { BackupMappers.toDTO(it) },
            settings = settings?.let { BackupMappers.toDTO(it) }
        )
        return try {
            json.encodeToString(ExportPayload.serializer(), payload)
        } catch (e: Exception) {
            "{}"
        }
    }
}
