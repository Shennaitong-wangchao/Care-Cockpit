package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.MedicationItem
import com.shennaitong.carecockpit.domain.model.MedicationLog
import java.time.Instant
import java.util.UUID

// C5 复查时间线：把用药变更（DoseChange）、焦虑发作、用药记录按时间纵向排成一条线，
// 给医生/用户回看「这段时间发生了什么、什么时候改的药」。纯函数、无 IO，可单测（对应 iOS ReviewTimelineService）。
// 红线：只摆事实（时间 + 发生了什么），不连因果、不下结论（R5/R6）。

// 时间线条目类型。用于 UI 上色/分组与图标区分。
enum class TimelineEntryKind(val rawValue: String) {
    DOSE_CHANGE("doseChange"),   // 用药剂量变更
    EPISODE("episode"),          // 焦虑/惊恐发作
    MEDICATION("medication");    // 单次用药记录

    val displayName: String
        get() = when (this) {
            DOSE_CHANGE -> "用药调整"
            EPISODE -> "焦虑发作"
            MEDICATION -> "用药"
        }
}

// 单条时间线条目（对应 iOS TimelineEntry）。
// id 用 「kind+sourceId」 保证稳定且双端一致，便于 UI key 与去重。
data class TimelineEntry(
    val kind: TimelineEntryKind,
    val time: Instant,
    val title: String,
    val detail: String,
    val sourceId: UUID
) {
    val id: String get() = "${kind.rawValue}:$sourceId"
}

object ReviewTimelineService {

    // 生成时间线：合并三类来源，按时间倒序（最近在前）。
    // 同一时刻的稳定排序：先按时间倒序，再按 kind 顺序、再按 id 字典序，保证确定性（双端对齐）。
    fun buildTimeline(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        medicationItems: List<MedicationItem>,
        since: Instant? = null,
        until: Instant? = null
    ): List<TimelineEntry> {
        val entries = mutableListOf<TimelineEntry>()

        // 用药剂量变更（来自药条目的用量历史）。标题带药名，详情写改后的剂量。
        for (item in medicationItems) {
            for (change in item.doseChanges) {
                entries.add(
                    TimelineEntry(
                        kind = TimelineEntryKind.DOSE_CHANGE,
                        time = change.changedAt,
                        title = "${item.name.ifBlank { "未命名药物" }} 调整用量",
                        detail = "调整为：${change.dose.ifBlank { "未填写" }}",
                        sourceId = change.id
                    )
                )
            }
        }

        // 焦虑发作。
        for (episode in episodes) {
            entries.add(
                TimelineEntry(
                    kind = TimelineEntryKind.EPISODE,
                    time = episode.startTime,
                    title = "焦虑/惊恐发作",
                    detail = "强度 ${episode.intensity}/10",
                    sourceId = episode.id
                )
            )
        }

        // 单次用药记录。
        for (log in medications) {
            entries.add(
                TimelineEntry(
                    kind = TimelineEntryKind.MEDICATION,
                    time = log.time,
                    title = log.medicineName.ifBlank { "用药记录" },
                    detail = "剂量：${log.doseText.ifBlank { "未填写" }}",
                    sourceId = log.id
                )
            )
        }

        // 时间窗过滤（闭区间，缺省不限）。
        val filtered = entries.filter { entry ->
            (since == null || !entry.time.isBefore(since)) &&
                (until == null || !entry.time.isAfter(until))
        }

        // 确定性排序：时间倒序 → kind 顺序 → id 字典序。
        return filtered.sortedWith(
            compareByDescending<TimelineEntry> { it.time.toEpochMilli() }
                .thenBy { it.kind.ordinal }
                .thenBy { it.id }
        )
    }
}
