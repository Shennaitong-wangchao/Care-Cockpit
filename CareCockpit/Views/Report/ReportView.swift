import SwiftData
import SwiftUI
import UIKit

struct ReportView: View {
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]

    @State private var selectedRange: DateRange = .last14
    @State private var selectedMode: ReportMode = .report
    @State private var redactionOptions = ExportRedactionOptions.none
    @State private var copied = false
    @State private var markdownFileURL: URL?
    @State private var pdfFileURL: URL?
    @State private var exportErrorMessage: String?

    private var markdown: String {
        ReportGenerator.generateMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: selectedRange,
            redactionOptions: redactionOptions
        )
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Picker("显示内容", selection: $selectedMode) {
                ForEach(ReportMode.allCases) { mode in
                    Text(mode.title).tag(mode)
                }
            }
            .pickerStyle(.segmented)
            .padding(.horizontal)
            .padding(.top)

            Picker("时间范围", selection: $selectedRange) {
                ForEach(DateRange.allCases) { range in
                    Text(range.title).tag(range)
                }
            }
            .pickerStyle(.segmented)
            .padding(.horizontal)

            if selectedMode == .report {
                reportContent
            } else if selectedMode == .trends {
                TrendsView(range: selectedRange)
            } else {
                WeeklyReviewView()
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .navigationTitle("复查包")
        .onChange(of: selectedRange) {
            copied = false
            markdownFileURL = nil
            pdfFileURL = nil
        }
        .onChange(of: redactionOptions) {
            copied = false
            markdownFileURL = nil
            pdfFileURL = nil
        }
        .alert("导出失败", isPresented: Binding(
            get: { exportErrorMessage != nil },
            set: { if !$0 { exportErrorMessage = nil } }
        )) {
            Button("知道了", role: .cancel) {}
        } message: {
            Text(exportErrorMessage ?? "稍后再试一次。")
        }
    }

    private var reportContent: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("复查前，把零散记录整理成一份可复制的摘要。")
                    .font(.callout)
                    .foregroundStyle(.secondary)

                Text(recordCountSummary)
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                DisclosureGroup {
                    VStack(alignment: .leading, spacing: 8) {
                        Toggle("隐藏具体药名", isOn: $redactionOptions.hidesMedicineName)
                        Toggle("隐藏剂量", isOn: $redactionOptions.hidesDose)
                        Toggle("隐藏详细备注", isOn: $redactionOptions.hidesDetailedNotes)
                        Toggle("隐藏具体时间，只显示日期", isOn: $redactionOptions.hidesExactTime)
                        Text(redactionOptions.isRedacted ? "导出时会隐藏部分敏感信息，你手机里的原始数据不会变。" : "医生复查时看完整记录更方便；脱不脱敏由你决定。")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.top, 8)
                } label: {
                    Label("分享前脱敏", systemImage: redactionOptions.isRedacted ? "eye.slash" : "eye")
                }

                ReportPreviewView(markdown: markdown)
                    .frame(minHeight: 360)

                HStack {
                    Button {
                        UIPasteboard.general.string = markdown
                        copied = true
                    } label: {
                        Label(copied ? "已复制" : "复制文本", systemImage: copied ? "checkmark" : "doc.on.doc")
                    }
                    .buttonStyle(.borderedProminent)

                    ShareLink(item: markdown) {
                        Label("分享文本", systemImage: "square.and.arrow.up")
                    }
                    .buttonStyle(.bordered)

                    Spacer()
                }

                VStack(alignment: .leading, spacing: 10) {
                    Button {
                        exportMarkdown()
                    } label: {
                        Label("生成 Markdown 文件", systemImage: "doc.plaintext")
                    }
                    .buttonStyle(.bordered)

                    if let markdownFileURL {
                        ShareLink(item: markdownFileURL) {
                            Label("分享 Markdown 文件", systemImage: "square.and.arrow.up")
                        }
                        .buttonStyle(.bordered)
                    }

                    Button {
                        exportPDF()
                    } label: {
                        Label("生成 PDF 文件", systemImage: "doc.richtext")
                    }
                    .buttonStyle(.bordered)

                    if let pdfFileURL {
                        ShareLink(item: pdfFileURL) {
                            Label("分享 PDF 文件", systemImage: "square.and.arrow.up")
                        }
                        .buttonStyle(.bordered)
                    }
                }
            }
            .padding()
        }
    }

    private var recordCountSummary: String {
        let start = selectedRange.startDate()
        let scopedEpisodes = episodes.filter { $0.startTime >= start }
        let scopedMedications = medications.filter { $0.time >= start }
        let scopedCheckIns = checkIns.filter { $0.date >= start }
        let scopedFrictions = frictions.filter { $0.time >= start }
        let scopedSleepSessions = SleepSessionAggregator.sessions(in: selectedRange, from: sleepSessions)
        return "这份报告根据\(selectedRange.title)内的 \(scopedEpisodes.count) 条焦虑记录、\(scopedMedications.count) 条用药记录、\(scopedCheckIns.count) 条每日状态、\(scopedFrictions.count) 条启动困难记录、\(scopedSleepSessions.count) 条睡眠记录生成。"
    }

    private func exportMarkdown() {
        do {
            markdownFileURL = try ReportFileExportService.writeMarkdownFile(markdown: markdown)
        } catch {
            exportErrorMessage = "Markdown 文件生成失败了：\(error.localizedDescription)"
        }
    }

    private func exportPDF() {
        do {
            pdfFileURL = try ReportFileExportService.writePDFFile(markdown: markdown)
        } catch {
            exportErrorMessage = "PDF 文件生成失败了：\(error.localizedDescription)"
        }
    }
}

private enum ReportMode: String, CaseIterable, Identifiable {
    case report
    case trends
    case weekly

    var id: String { rawValue }

    var title: String {
        switch self {
        case .report:
            return "复查包"
        case .trends:
            return "趋势"
        case .weekly:
            return "周回顾"
        }
    }
}

#Preview {
    NavigationStack {
        ReportView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
