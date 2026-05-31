package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.QuestionListItem
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.report.ReportContext
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

// C3 问诊清单生成（对应 iOS QuestionListService）。
// 根据近期记录，用模板化问题列出「想问医生的事」。内存生成，用户勾选后可带进复查。
//
// 红线（R5/R6）：
// - 只用预置模板拼接，绝不自由生成医疗结论。
// - 全部是「想问医生……」「是否需要……」式转介/疑问句，不下诊断、不给用药增减建议、不连因果。
// - 问题基于记录量的阈值触发（如发作较多/药后困倦），措辞是「想问」而非「应该」。
object QuestionListService {

    // 用确定性 UUID（由 sourceRef + 文案派生）保证同输入同 id，便于双端对齐与 UI 勾选状态稳定。
    private fun deterministicId(sourceRef: String, question: String): UUID =
        UUID.nameUUIDFromBytes("$sourceRef|$question".toByteArray(Charsets.UTF_8))

    private fun item(sourceRef: String, question: String): QuestionListItem =
        QuestionListItem(id = deterministicId(sourceRef, question), question = question, sourceRef = sourceRef)

    // 生成问诊清单。复用 ReportContext 的「选数据+统计」，保证与复查包口径一致（同一时间窗、同样阈值来源）。
    fun generate(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession>,
        range: DateRange = DateRange.LAST14,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<QuestionListItem> {
        val context = ReportContext.build(
            episodes = episodes,
            medications = medications,
            checkIns = checkIns,
            frictions = frictions,
            sleepSessions = sleepSessions,
            range = range,
            now = now,
            zone = zone,
            redactionOptions = ExportRedactionOptions.NONE
        )

        val items = mutableListOf<QuestionListItem>()

        // 通用问题：始终列出，作为基础清单。
        items.add(item("general", "接下来这段时间，哪些状态最值得我继续记录？"))
        items.add(item("general", "复诊前如果明显不舒服，我应该先联系谁、怎么描述自己的情况？"))

        // 焦虑相关：有发作时追加；发作较多（≥ 阈值）时再追加一条转介式问题。
        if (context.episodeCount > 0) {
            items.add(item("episode", "最近的焦虑/惊恐发作情况，复诊时需要进一步评估吗？"))
            context.topTriggers.firstOrNull()?.let {
                items.add(item("episode", "「${it.first}」这个触发因素，需不需要记录得更具体一点？"))
            }
        }
        if (context.episodeCount >= HIGH_EPISODE_THRESHOLD) {
            // 转介、非诊断：用「想问」「是否需要」，不说「病情加重/该加药」。
            items.add(item("episode", "最近发作较多的几天，想问医生是否需要调整记录或复诊安排？"))
        }

        // 用药相关。
        if (context.medicationCount > 0) {
            items.add(item("medication", "目前的用药记录方式，对医生判断够不够用？"))
        }
        if (context.fatigueRelatedCount > 0) {
            items.add(item("medication", "用药后困倦或乏力出现了 ${context.fatigueRelatedCount} 次，想问医生有没有影响到白天的学习和生活？"))
        }

        // 睡眠相关。
        if (context.sleepStats.sessionCount > 0) {
            items.add(item("sleep", "白天犯困和吃药的时间有没有关系，想请医生帮我看看？"))
            val stillTired = (context.sleepStats.afterWakeCounts["仍然困"] ?: 0) +
                (context.sleepStats.afterWakeCounts["头昏"] ?: 0)
            if (stillTired > 0) {
                items.add(item("sleep", "醒来还困、头昏出现了 $stillTired 次，复诊时需要重点跟医生说吗？"))
            }
        }

        // 启动困难相关。
        context.topFrictions.firstOrNull()?.let {
            items.add(item("friction", "「${it.first}」这种启动困难，想问医生和睡眠、精力或药后状态有没有关系？"))
        }

        // 去重（按确定性 id），保持插入顺序。
        return items.distinctBy { it.id }
    }

    // 发作「较多」的阈值：近窗内 ≥ 5 次视为可向医生提一句（纯计数触发，不构成诊断）。
    private const val HIGH_EPISODE_THRESHOLD = 5
}
