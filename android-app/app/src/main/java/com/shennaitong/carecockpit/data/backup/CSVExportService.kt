package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.core.FileDateFormatter
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant
import java.time.ZoneId

// C6 结构化记录导出：CSV（对应 iOS CSVExportService）。
// 每类记录一张表，列固定、字段顺序稳定，便于在 Excel/数据分析里直接打开。
// 走 AD4 管线同款 ExportRedactionOptions：脱敏只控制「显示/隐藏」，不改写原始记录内容（与报告/复查包一致）。
// 红线：CSV 是纯数据搬运，不含任何分析/评价/因果措辞（R5/R6 不适用文案，但仍不得引入诊断字段）。
object CSVExportService {

    // RFC 4180 CSV 转义：含逗号/引号/换行时整段加双引号，内部引号翻倍。
    private fun escape(field: String): String {
        val needsQuote = field.contains(',') || field.contains('"') ||
            field.contains('\n') || field.contains('\r')
        val escaped = field.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    private fun row(values: List<String>): String = values.joinToString(",") { escape(it) }

    // 列表字段（标签/症状等）在单元格里用「; 」拼接，避免与 CSV 分隔符冲突。
    private fun joinList(values: List<String>): String =
        values.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("; ")

    // 时间格式：脱敏开精确时间时只给到「日」，否则给 ISO-8601（稳定、机器可读）。
    private fun formatTime(instant: Instant, redaction: ExportRedactionOptions, zone: ZoneId): String =
        if (redaction.hidesExactTime) FileDateFormatter.dayStamp(instant, zone) else instant.toString()

    private const val REDACTED = "[已隐藏]"

    // 每日状态 CSV。
    fun checkInsCSV(
        checkIns: List<DailyCheckIn>,
        redaction: ExportRedactionOptions = ExportRedactionOptions.NONE,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val header = listOf(
            "id", "date", "moodScore", "anxietyScore", "energyScore",
            "sleepHours", "sleepQuality", "bodyStatus", "startupDifficulty", "note", "tags"
        )
        val rows = checkIns.map {
            row(listOf(
                it.id.toString(),
                formatTime(it.date, redaction, zone),
                it.moodScore.toString(),
                it.anxietyScore.toString(),
                it.energyScore.toString(),
                it.sleepHours.toString(),
                it.sleepQuality.toString(),
                it.bodyStatus ?: "",
                it.startupDifficulty.toString(),
                if (redaction.hidesDetailedNotes) REDACTED else it.note,
                joinList(it.tags)
            ))
        }
        return (listOf(row(header)) + rows).joinToString("\n")
    }

    // 焦虑发作 CSV。
    fun episodesCSV(
        episodes: List<AnxietyEpisode>,
        redaction: ExportRedactionOptions = ExportRedactionOptions.NONE,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val header = listOf(
            "id", "startTime", "endTime", "intensity", "symptoms", "triggers",
            "copingActions", "medicationTaken", "note", "tags"
        )
        val rows = episodes.map {
            row(listOf(
                it.id.toString(),
                formatTime(it.startTime, redaction, zone),
                it.endTime?.let { e -> formatTime(e, redaction, zone) } ?: "",
                it.intensity.toString(),
                joinList(it.symptoms),
                joinList(it.triggers),
                joinList(it.copingActions),
                it.medicationTaken.toString(),
                if (redaction.hidesDetailedNotes) REDACTED else it.note,
                joinList(it.tags)
            ))
        }
        return (listOf(row(header)) + rows).joinToString("\n")
    }

    // 用药 CSV。药名/剂量受脱敏档位控制（最强档对外分享时隐藏）。
    fun medicationsCSV(
        medications: List<MedicationLog>,
        redaction: ExportRedactionOptions = ExportRedactionOptions.NONE,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val header = listOf(
            "id", "time", "medicineName", "doseText", "reason", "effectOnsetMinutes",
            "sedationLevel", "sedationDurationHours", "sideEffects", "note", "tags"
        )
        val rows = medications.map {
            row(listOf(
                it.id.toString(),
                formatTime(it.time, redaction, zone),
                if (redaction.hidesMedicineName) REDACTED else it.medicineName,
                if (redaction.hidesDose) REDACTED else it.doseText,
                it.reason,
                it.effectOnsetMinutes?.toString() ?: "",
                it.sedationLevel.toString(),
                it.sedationDurationHours?.toString() ?: "",
                joinList(it.sideEffects),
                if (redaction.hidesDetailedNotes) REDACTED else it.note,
                joinList(it.tags)
            ))
        }
        return (listOf(row(header)) + rows).joinToString("\n")
    }

    // 学习启动困难 CSV。
    fun frictionsCSV(
        frictions: List<StudyFrictionLog>,
        redaction: ExportRedactionOptions = ExportRedactionOptions.NONE,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val header = listOf(
            "id", "time", "subject", "plannedTask", "frictionTypes",
            "minimumNextStep", "completedMinimumStep", "note"
        )
        val rows = frictions.map {
            row(listOf(
                it.id.toString(),
                formatTime(it.time, redaction, zone),
                it.subject ?: "",
                it.plannedTask,
                joinList(it.frictionTypes),
                it.minimumNextStep,
                it.completedMinimumStep.toString(),
                if (redaction.hidesDetailedNotes) REDACTED else it.note
            ))
        }
        return (listOf(row(header)) + rows).joinToString("\n")
    }

    // 睡眠 CSV。source/externalId 一并导出，便于追溯导入来源。
    fun sleepSessionsCSV(
        sleepSessions: List<SleepSession>,
        redaction: ExportRedactionOptions = ExportRedactionOptions.NONE,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val header = listOf(
            "id", "startTime", "endTime", "durationMinutes", "sleepType", "sleepQuality",
            "wakeEnergy", "wakeMood", "preSleepState", "afterWakeState",
            "relatedMedication", "relatedAnxiety", "relatedIllness", "note", "source"
        )
        val rows = sleepSessions.map {
            row(listOf(
                it.id.toString(),
                formatTime(it.startTime, redaction, zone),
                it.endTime?.let { e -> formatTime(e, redaction, zone) } ?: "",
                it.effectiveDurationMinutes?.toString() ?: "",
                it.sleepType,
                it.sleepQuality.toString(),
                it.wakeEnergy.toString(),
                it.wakeMood.toString(),
                joinList(it.preSleepState),
                joinList(it.afterWakeState),
                it.relatedMedication.toString(),
                it.relatedAnxiety.toString(),
                it.relatedIllness.toString(),
                if (redaction.hidesDetailedNotes) REDACTED else it.note,
                it.source.rawValue
            ))
        }
        return (listOf(row(header)) + rows).joinToString("\n")
    }

    // 合并导出：单个 .csv 文件内分节，每节一个「# 节名」标记行 + 该类表头 + 数据行，节间空行分隔。
    // 单文件便于分享；分节保留各类固定列。空类型不输出节（与报告管线「无记录则收敛」一致）。
    fun combinedCSV(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession>,
        redaction: ExportRedactionOptions = ExportRedactionOptions.NONE,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val sections = buildList {
            if (checkIns.isNotEmpty()) add("# dailyCheckIns" to checkInsCSV(checkIns, redaction, zone))
            if (episodes.isNotEmpty()) add("# anxietyEpisodes" to episodesCSV(episodes, redaction, zone))
            if (medications.isNotEmpty()) add("# medicationLogs" to medicationsCSV(medications, redaction, zone))
            if (frictions.isNotEmpty()) add("# studyFrictionLogs" to frictionsCSV(frictions, redaction, zone))
            if (sleepSessions.isNotEmpty()) add("# sleepSessions" to sleepSessionsCSV(sleepSessions, redaction, zone))
        }
        if (sections.isEmpty()) return "# (no records)"
        return sections.joinToString("\n\n") { (label, body) -> "$label\n$body" }
    }
}
