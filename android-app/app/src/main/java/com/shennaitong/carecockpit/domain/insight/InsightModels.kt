package com.shennaitong.carecockpit.domain.insight

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.LocalDate
import java.time.ZoneId

// Wave 2 洞察引擎数据契约（对应 iOS 同名类型，字段同名同语义，守 R9 双端对齐）。
// 见 docs/INSIGHT_SPEC.md §2/§3：引擎是纯函数，输入记录快照 + today + zone，输出 [InsightCard]。

// 参与数据类型的标准字符串（involvedTypes 用），双端必须用同一组字面量与排序。
// 规范顺序（canonical order）：sleep > anxiety > medication > checkin > friction。
object InsightDataType {
    const val SLEEP = "sleep"
    const val ANXIETY = "anxiety"
    const val MEDICATION = "medication"
    const val CHECKIN = "checkin"
    const val FRICTION = "friction"

    // involvedTypes 的稳定排序基准；引擎按此顺序过滤出「窗内有数据」的类型，保证两端逐字段一致。
    val canonicalOrder: List<String> = listOf(SLEEP, ANXIETY, MEDICATION, CHECKIN, FRICTION)
}

// 洞察类别。rawValue 是跨端序列化口径（小写），priority 是 §5 排序优先级（越小越靠前）。
// cooccurrence(0) > baseline(1) > descriptive(2)。
enum class InsightCategory(val rawValue: String, val priority: Int) {
    COOCCURRENCE("cooccurrence", 0),
    BASELINE("baseline", 1),
    DESCRIPTIVE("descriptive", 2)
}

// 引擎输入契约（§2）。归日：发作/用药/状态/学习按各自时间戳归日；睡眠复用 SleepSessionAggregator.attributionDate。
// today 显式传入（无隐式 now），zone 决定归日时区，保证确定性与可对拍。
data class InsightInput(
    val checkIns: List<DailyCheckIn> = emptyList(),
    val episodes: List<AnxietyEpisode> = emptyList(),
    val medications: List<MedicationLog> = emptyList(),
    val sleeps: List<SleepSession> = emptyList(),
    val frictions: List<StudyFrictionLog> = emptyList(),
    val today: LocalDate,
    val zone: ZoneId
)

// 输出契约（§3）。卡片不含最终文案——文案在展示层用 templateId + params 查 InsightTemplates 渲染。
// id 确定性 = templateId + "@" + 主时间窗起始日（ISO），保证两端同 ID、天然可去重。
// severity 永远 info：不分级、不报警（守 R8）。
data class InsightCard(
    val id: String,
    val templateId: String,
    val category: InsightCategory,
    val windowStart: LocalDate,
    val windowEnd: LocalDate,
    val involvedTypes: List<String>,
    val params: Map<String, String>,
    val severity: String = SEVERITY_INFO
) {
    companion object {
        const val SEVERITY_INFO = "info"

        // 确定性 ID 构造：templateId#windowStart。双端必须用同一分隔符与日期格式（LocalDate.toString = ISO-8601）。
        // 分隔符为 '#'，与 iOS InsightCard.id 及 docs/fixtures/insight_expected.json 对齐（R9 对拍）。
        fun makeId(templateId: String, windowStart: LocalDate): String =
            "$templateId#$windowStart"
    }
}
