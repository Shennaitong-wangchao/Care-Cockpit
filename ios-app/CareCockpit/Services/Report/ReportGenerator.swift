import Foundation

// 复查包生成门面（AD4 插件化管线入口）。
// 重构：原先在此文件内的「过滤 + 统计 + 拼字符串」一锅烩，已拆成管线四阶段：
//   选数据 ReportDataSelector → 脱敏 ExportRedactionOptions → 排版 ReportLayout → 渲染 ReportRenderer。
// 本类型只做编排与对外 API 兼容，保证既有调用点与测试不变（C1：新结构作为增强，旧测试全绿）。
struct ReportGenerator {

    // 兼容入口：默认医生视角、完整结构。签名与重构前完全一致。
    static func generateMarkdown(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession] = [],
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current,
        redactionOptions: ExportRedactionOptions = .none
    ) -> String {
        generateDoctorVisitPacketMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: range,
            now: now,
            calendar: calendar,
            redactionOptions: redactionOptions
        )
    }

    static func generateDoctorVisitPacketMarkdown(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession] = [],
        doseChanges: [DoseChange] = [],
        doctorVisitDate: Date? = nil,
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current,
        redactionOptions: ExportRedactionOptions = .none
    ) -> String {
        run(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            doseChanges: doseChanges,
            doctorVisitDate: doctorVisitDate,
            range: range,
            now: now,
            calendar: calendar,
            audience: .doctor,
            includedTypes: [],
            redactionOptions: redactionOptions
        )
    }

    // C4 多受众入口：按 ExportProfile（受众 + 脱敏档位 + 纳入数据类型）走同一管线。
    static func generate(
        profile: ExportProfile,
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession] = [],
        doseChanges: [DoseChange] = [],
        doctorVisitDate: Date? = nil,
        range: DateRange,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> String {
        // 脱敏档位 → 脱敏选项映射；纳入类型为空时取受众默认集合。
        let redaction = ReportRedactionMapping.options(for: profile.redactionLevel)
        let parsed = ReportAudienceDefaults.parse(profile.includedDataTypes)
        let includedTypes = parsed.isEmpty
            ? ReportAudienceDefaults.includedTypes(for: profile.audience)
            : parsed

        return run(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            doseChanges: doseChanges,
            doctorVisitDate: doctorVisitDate,
            range: range,
            now: now,
            calendar: calendar,
            audience: profile.audience,
            includedTypes: includedTypes,
            redactionOptions: redaction
        )
    }

    // 管线编排：选数据 → 组装上下文（脱敏/受众/纳入类型）→ 取布局 → 渲染。
    private static func run(
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        checkIns: [DailyCheckIn],
        frictions: [StudyFrictionLog],
        sleepSessions: [SleepSession],
        doseChanges: [DoseChange],
        doctorVisitDate: Date?,
        range: DateRange,
        now: Date,
        calendar: Calendar,
        audience: ExportAudience,
        includedTypes: Set<ReportDataType>,
        redactionOptions: ExportRedactionOptions
    ) -> String {
        let data = ReportDataSelector.select(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: range,
            now: now,
            calendar: calendar
        )
        let context = ReportRenderContext(
            data: data,
            redactionOptions: redactionOptions,
            audience: audience,
            includedTypes: includedTypes
        )
        let sections = ReportLayout.sections(
            for: audience,
            doseChanges: doseChanges,
            doctorVisitDate: doctorVisitDate
        )
        return ReportRenderer.render(sections: sections, context: context)
    }

    // MARK: - 兼容 shim（保留对外旧 API；内部已迁移到 ReportFormatting）
    static func topThree(_ values: [String]) -> [(String, Int)] {
        ReportFormatting.topThree(values)
    }

    static func topItems(_ values: [String], limit: Int) -> [(String, Int)] {
        ReportFormatting.topItems(values, limit: limit)
    }
}
