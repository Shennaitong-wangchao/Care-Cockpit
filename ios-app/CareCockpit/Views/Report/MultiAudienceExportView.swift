import SwiftUI
import UIKit

// C4 多受众导出视图：选受众（医生/家长/自己）→ 自动套对应脱敏档位与纳入数据类型 → 走同一 AD4 管线生成报告。
// 受众与脱敏档位可分别覆盖；预览实时刷新。守 R5/R6：报告内容全部来自模板化的 ReportGenerator 管线。
struct MultiAudienceExportView: View {
    let episodes: [AnxietyEpisode]
    let medications: [MedicationLog]
    let checkIns: [DailyCheckIn]
    let frictions: [StudyFrictionLog]
    let sleepSessions: [SleepSession]
    let doseChanges: [DoseChange]
    let doctorVisitDate: Date?
    let range: DateRange

    @State private var audience: ExportAudience = .doctor
    @State private var redactionLevel: RedactionLevel = .minimal
    @State private var copied = false

    // 受众变化时把脱敏档位重置为该受众的推荐默认（用户仍可再调）。
    private func recommendedLevel(for audience: ExportAudience) -> RedactionLevel {
        switch audience {
        case .doctor: return .minimal
        case .family: return .standard
        case .myself: return .minimal
        }
    }

    private var profile: ExportProfile {
        ExportProfile(
            audience: audience,
            redactionLevel: redactionLevel,
            includedDataTypes: [] // 空 → 走受众默认纳入集合
        )
    }

    private var markdown: String {
        ReportGenerator.generate(
            profile: profile,
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            doseChanges: doseChanges,
            doctorVisitDate: doctorVisitDate,
            range: range
        )
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Spacing.lg) {
                Text("给不同的人看，可以选择不同的脱敏档位。原始数据始终只存在你这台设备上。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                VStack(alignment: .leading, spacing: Spacing.sm) {
                    Text("给谁看")
                        .font(.subheadline.weight(.medium))
                    Picker("受众", selection: $audience) {
                        ForEach(ExportAudience.allCases, id: \.self) { audience in
                            Text(audience.displayName).tag(audience)
                        }
                    }
                    .pickerStyle(.segmented)
                }

                VStack(alignment: .leading, spacing: Spacing.sm) {
                    Text("脱敏档位")
                        .font(.subheadline.weight(.medium))
                    Picker("脱敏档位", selection: $redactionLevel) {
                        ForEach(RedactionLevel.allCases, id: \.self) { level in
                            Text(level.displayName).tag(level)
                        }
                    }
                    .pickerStyle(.segmented)
                    Text(redactionHint)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }

                ReportPreviewView(markdown: markdown)
                    .frame(minHeight: 320)

                HStack {
                    Button {
                        UIPasteboard.general.string = markdown
                        copied = true
                    } label: {
                        Label(copied ? "已复制" : "复制文本", systemImage: copied ? "checkmark" : "doc.on.doc")
                    }
                    .buttonStyle(.borderedProminent)

                    ShareLink(item: markdown) {
                        Label("分享", systemImage: "square.and.arrow.up")
                    }
                    .buttonStyle(.bordered)
                }

                structuredExportSection
            }
            .padding()
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .navigationTitle("多受众导出")
        .onChange(of: audience) {
            redactionLevel = recommendedLevel(for: audience)
            copied = false
        }
        .onChange(of: redactionLevel) { copied = false }
    }

    // C6 结构化导出：CSV（表格软件）+ FHIR-lite（非正式医疗数据交换）。
    // 走 AD4 管线的兄弟格式，导出全量原始记录，不受脱敏档位影响（面向「自己导出」）。
    private var csv: String {
        CSVExportService.export(
            checkIns: checkIns, episodes: episodes, medications: medications,
            frictions: frictions, sleepSessions: sleepSessions
        )
    }

    private var fhirJSON: String {
        FHIRLiteExportService.export(checkIns: checkIns, sleepSessions: sleepSessions)
    }

    @ViewBuilder
    private var structuredExportSection: some View {
        VStack(alignment: .leading, spacing: Spacing.sm) {
            Text("结构化导出")
                .font(.subheadline.weight(.medium))
            Text("CSV 适合用表格软件打开；FHIR-lite 是基础 Observation 映射，仅供个人导出，不是正式医疗数据交换。两种都导出你记录的原始数据。")
                .font(.footnote)
                .foregroundStyle(.secondary)
            HStack {
                ShareLink(
                    item: csv,
                    preview: SharePreview("记录 CSV")
                ) {
                    Label("导出 CSV", systemImage: "tablecells")
                }
                .buttonStyle(.bordered)

                ShareLink(
                    item: fhirJSON,
                    preview: SharePreview("FHIR-lite JSON")
                ) {
                    Label("导出 FHIR-lite", systemImage: "doc.text")
                }
                .buttonStyle(.bordered)
            }
        }
    }

    private var redactionHint: String {
        switch redactionLevel {
        case .minimal:
            return "不脱敏，信息最全，适合给医生看。"
        case .standard:
            return "隐藏详细备注和具体时刻，适合给家长看。"
        case .strict:
            return "隐藏药名、剂量、备注和精确时间，适合对外分享。"
        }
    }
}
