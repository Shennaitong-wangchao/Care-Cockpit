package com.shennaitong.carecockpit.domain.service

import com.shennaitong.carecockpit.core.DateRange
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.report.ReportContext
import com.shennaitong.carecockpit.domain.service.report.ReportPipeline
import com.shennaitong.carecockpit.domain.service.report.ReportPipelines
import java.time.Instant
import java.time.ZoneId
import com.shennaitong.carecockpit.domain.service.ReportFormatting as F

// 对应 iOS Services/Report/ReportGenerator.swift。生成「复查包」Markdown。
//
// C1+AD4：内部已重构为插件化管线（选数据→ReportContext / 排版渲染→ReportSection / 串联→ReportPipeline）。
// 本 object 退化为对外 facade：保持原有 API 与默认输出逐字节不变（老测试照常通过），
// 同时新增 generateClinicalSummaryMarkdown 暴露临床摘要增强结构（C1）。
object ReportGenerator {

    fun generateMarkdown(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        range: DateRange,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE
    ): String = generateDoctorVisitPacketMarkdown(
        episodes, medications, checkIns, frictions, sleepSessions, range, now, zone, redactionOptions
    )

    // 默认复查包（与历史输出逐字节一致）。
    fun generateDoctorVisitPacketMarkdown(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        range: DateRange,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE
    ): String = render(
        ReportPipelines.default,
        episodes, medications, checkIns, frictions, sleepSessions, range, now, zone, redactionOptions
    )

    // C1 临床摘要增强结构：开头加「主诉摘要」，分节顺序贴近病历沟通。作为增强，调用方显式选用。
    fun generateClinicalSummaryMarkdown(
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession> = emptyList(),
        range: DateRange,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        redactionOptions: ExportRedactionOptions = ExportRedactionOptions.NONE
    ): String = render(
        ReportPipelines.clinical,
        episodes, medications, checkIns, frictions, sleepSessions, range, now, zone, redactionOptions
    )

    fun topThree(values: List<String>): List<Pair<String, Int>> = F.topItems(values, 3)

    fun topItems(values: List<String>, limit: Int): List<Pair<String, Int>> = F.topItems(values, limit)

    // 统一入口：构建 Context（选数据+统计）后交给指定管线渲染。
    private fun render(
        pipeline: ReportPipeline,
        episodes: List<AnxietyEpisode>,
        medications: List<MedicationLog>,
        checkIns: List<DailyCheckIn>,
        frictions: List<StudyFrictionLog>,
        sleepSessions: List<SleepSession>,
        range: DateRange,
        now: Instant,
        zone: ZoneId,
        redactionOptions: ExportRedactionOptions
    ): String {
        val context = ReportContext.build(
            episodes = episodes,
            medications = medications,
            checkIns = checkIns,
            frictions = frictions,
            sleepSessions = sleepSessions,
            range = range,
            now = now,
            zone = zone,
            redactionOptions = redactionOptions
        )
        return pipeline.render(context)
    }
}
