package com.shennaitong.carecockpit.domain.service.report

// AD4 管线配置：集中定义「默认复查包」与「临床增强版」两条 section 顺序。
// 新增受众/格式或调整临床结构只改这里的 list，不动 ReportPipeline 主干与各 section 实现。
object ReportPipelines {

    // 默认复查包：逐节对齐旧 ReportGenerator 的拼接顺序，产出与历史输出逐字节一致（保证老测试通过）。
    val defaultSections: List<ReportSection> = listOf(
        TitleSection,
        DataRangeSection,
        OverviewSection,
        SleepRecoverySection,
        TrendSummarySection,
        MedicationTableSection,
        EpisodeTimelineSection,
        FrictionSummarySection,
        DoctorQuestionsSection,
        SafetyFooterSection
    )

    // C1 临床摘要结构：在默认结构基础上，开头插入「主诉摘要」，顺序贴近病历沟通：
    // 主诉摘要 → 数据范围 → 状态概览 → 时间线（发作）→ 用药沟通表 → 睡眠 → 趋势 → 问诊清单 → 安全提示。
    // 仅当调用方显式选用临床增强时启用（C1 契约：新结构作为增强，可加开关）。
    val clinicalSections: List<ReportSection> = listOf(
        TitleSection,
        ChiefComplaintSection,
        DataRangeSection,
        OverviewSection,
        EpisodeTimelineSection,
        MedicationTableSection,
        SleepRecoverySection,
        TrendSummarySection,
        FrictionSummarySection,
        DoctorQuestionsSection,
        SafetyFooterSection
    )

    val default: ReportPipeline = ReportPipeline(defaultSections)
    val clinical: ReportPipeline = ReportPipeline(clinicalSections)
}
