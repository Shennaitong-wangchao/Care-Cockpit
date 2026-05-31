import Foundation

// AD4 管线「排版」阶段：定义报告由哪些 section、按什么顺序组成。
// 新增 section 只需在这里插入一行，不改渲染主干（契约 §3b C1 插件化）。
// 临床结构（契约要求）：主诉摘要 → 时间线 → 用药沟通表 → 趋势图 → 问诊清单 → 安全提示。
// 为保持既有报告测试全绿，旧 section（状态概览/睡眠/焦虑时间线/启动摩擦）作为增强一并保留并穿插其中。
enum ReportLayout {
    // 默认（医生）布局：完整临床结构 + 全部旧 section。
    // 顺序设计：先给 30 秒主诉摘要，再铺数据范围与状态概览，随后复查时间线串起关键事件，
    // 然后睡眠/用药/趋势/发作/启动摩擦的明细，最后问诊清单与安全提示收尾。
    static func sections(
        for audience: ExportAudience,
        doseChanges: [DoseChange],
        doctorVisitDate: Date?
    ) -> [ReportSection] {
        [
            ChiefComplaintSection(),
            DataRangeSection(),
            StatusOverviewSection(),
            ReviewTimelineSection(doseChanges: doseChanges, doctorVisitDate: doctorVisitDate),
            SleepRecoverySection(),
            MedicationTableSection(),
            TrendSummarySection(),
            EpisodeTimelineSection(),
            StudyFrictionSection(),
            DoctorQuestionsSection(),
            SafetyNoticeSection()
        ]
    }
}

// RedactionLevel ↔ ExportRedactionOptions 的映射（契约 §3b C4：三档脱敏映射在 Service 层）。
// minimal 不脱敏（自己看，信息最全）；standard 适度（家长：隐藏详细备注与精确时刻）；
// strict 最强（对外分享：隐藏药名、剂量、备注、紧急电话、精确时刻）。
enum ReportRedactionMapping {
    static func options(for level: RedactionLevel) -> ExportRedactionOptions {
        switch level {
        case .minimal:
            return .none
        case .standard:
            return ExportRedactionOptions(
                hidesDetailedNotes: true,
                hidesExactTime: true
            )
        case .strict:
            return ExportRedactionOptions(
                hidesMedicineName: true,
                hidesDose: true,
                hidesDetailedNotes: true,
                hidesEmergencyPhone: true,
                hidesExactTime: true
            )
        }
    }
}

// 受众默认纳入的数据类型（当 ExportProfile.includedDataTypes 为空时用）。
// 医生：全部；家长：聚焦焦虑/用药/睡眠/状态（默认不带学习启动摩擦细节）；自己：全部。
enum ReportAudienceDefaults {
    static func includedTypes(for audience: ExportAudience) -> Set<ReportDataType> {
        switch audience {
        case .doctor, .myself:
            return [] // 空集合 = 全部纳入
        case .family:
            return [.checkin, .anxiety, .medication, .sleep]
        }
    }

    // 把字符串数据类型（ExportProfile.includedDataTypes / "anxiety" 等）解析成枚举集合，未知值忽略。
    static func parse(_ rawValues: [String]) -> Set<ReportDataType> {
        Set(rawValues.compactMap { ReportDataType(rawValue: $0) })
    }
}
