package com.shennaitong.carecockpit.data.backup

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.SleepSession
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

// C6 可选的 FHIR-lite 导出（对应 iOS FHIRLiteExportService）。
// 把本机记录映射成最小可用的 FHIR R4 Observation 资源，打包成一个 Bundle(type=collection)。
// 「lite」= 只覆盖基础 Observation 子集，便于他方系统粗略读取；不是正式医疗数据交换（无 Patient/Encounter/编码体系完整映射）。
// 红线：纯数据搬运，不含分析/评价/因果（R5/R6）。每个资源带自定义扩展标注「非正式医疗数据交换」，避免被误当作权威临床数据。
object FHIRLiteExportService {

    private val json = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
        encodeDefaults = true
        explicitNulls = false
    }

    // 标注：明确这是非正式导出，仅供个人记录粗略交换参考。
    const val DISCLAIMER =
        "Care Cockpit FHIR-lite export. Personal self-tracked records only, not a formal medical data exchange or clinical record."

    // ---- 最小 FHIR 资源模型（只保留导出所需字段，避免引入完整 FHIR 依赖）----

    @Serializable
    data class Coding(val system: String? = null, val code: String? = null, val display: String? = null)

    @Serializable
    data class CodeableConcept(val coding: List<Coding> = emptyList(), val text: String? = null)

    @Serializable
    data class Quantity(val value: Double? = null, val unit: String? = null)

    @Serializable
    data class Observation(
        val resourceType: String = "Observation",
        val id: String,
        val status: String = "final",
        val code: CodeableConcept,
        val effectiveDateTime: String,
        val valueQuantity: Quantity? = null,
        val valueString: String? = null,
        @SerialName("_note") val note: String = DISCLAIMER
    )

    @Serializable
    data class BundleEntry(val resource: Observation)

    @Serializable
    data class Bundle(
        val resourceType: String = "Bundle",
        val type: String = "collection",
        val timestamp: String,
        @SerialName("_disclaimer") val disclaimer: String = DISCLAIMER,
        val entry: List<BundleEntry> = emptyList()
    )

    // LOINC/自定义编码：能对上 LOINC 的用 LOINC，对不上的用 app 自有 system + text 兜底。
    private const val LOINC = "http://loinc.org"
    private const val APP_SYSTEM = "https://carecockpit.app/fhir/code"

    private fun concept(code: String, display: String, useLoinc: Boolean): CodeableConcept =
        CodeableConcept(
            coding = listOf(Coding(system = if (useLoinc) LOINC else APP_SYSTEM, code = code, display = display)),
            text = display
        )

    // 每日状态 -> 多条 Observation（情绪/焦虑/精力/睡眠时长评分）。睡眠时长用 LOINC 93832-4。
    private fun observationsFor(checkIn: DailyCheckIn): List<Observation> {
        val t = checkIn.date.toString()
        val base = checkIn.id.toString()
        return listOf(
            Observation(
                id = "$base-mood",
                code = concept("mood-score", "Self-reported mood score (0-10)", useLoinc = false),
                effectiveDateTime = t,
                valueQuantity = Quantity(checkIn.moodScore.toDouble(), "score")
            ),
            Observation(
                id = "$base-anxiety",
                code = concept("anxiety-score", "Self-reported anxiety score (0-10)", useLoinc = false),
                effectiveDateTime = t,
                valueQuantity = Quantity(checkIn.anxietyScore.toDouble(), "score")
            ),
            Observation(
                id = "$base-energy",
                code = concept("energy-score", "Self-reported energy score (0-10)", useLoinc = false),
                effectiveDateTime = t,
                valueQuantity = Quantity(checkIn.energyScore.toDouble(), "score")
            ),
            Observation(
                id = "$base-sleep-hours",
                code = concept("93832-4", "Sleep duration", useLoinc = true),
                effectiveDateTime = t,
                valueQuantity = Quantity(checkIn.sleepHours, "h")
            )
        )
    }

    // 焦虑发作 -> 一条强度 Observation（valueQuantity 强度评分）。
    private fun observationFor(episode: AnxietyEpisode): Observation =
        Observation(
            id = "${episode.id}-intensity",
            code = concept("anxiety-episode-intensity", "Self-reported anxiety episode intensity (0-10)", useLoinc = false),
            effectiveDateTime = episode.startTime.toString(),
            valueQuantity = Quantity(episode.intensity.toDouble(), "score")
        )

    // 睡眠会话 -> 一条睡眠时长 Observation（分钟换算小时，LOINC 93832-4）。
    private fun observationFor(session: SleepSession): Observation? {
        val minutes = session.effectiveDurationMinutes ?: return null
        return Observation(
            id = "${session.id}-sleep-duration",
            code = concept("93832-4", "Sleep duration", useLoinc = true),
            effectiveDateTime = session.startTime.toString(),
            valueQuantity = Quantity(minutes / 60.0, "h")
        )
    }

    // 组装 Bundle。受众脱敏对 FHIR-lite 不暴露备注/药名（默认只导出数值型 Observation，天然不含敏感自由文本）。
    fun makeBundle(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        sleepSessions: List<SleepSession>,
        now: Instant = Instant.now()
    ): Bundle {
        val observations = buildList {
            checkIns.forEach { addAll(observationsFor(it)) }
            episodes.forEach { add(observationFor(it)) }
            sleepSessions.forEach { observationFor(it)?.let { o -> add(o) } }
        }
        return Bundle(
            timestamp = now.toString(),
            entry = observations.map { BundleEntry(it) }
        )
    }

    fun export(
        checkIns: List<DailyCheckIn>,
        episodes: List<AnxietyEpisode>,
        sleepSessions: List<SleepSession>,
        now: Instant = Instant.now()
    ): String =
        try {
            json.encodeToString(Bundle.serializer(), makeBundle(checkIns, episodes, sleepSessions, now))
        } catch (e: Exception) {
            "{}"
        }
}
