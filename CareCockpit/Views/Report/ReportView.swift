import SwiftData
import SwiftUI
import UIKit

struct ReportView: View {
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]

    @State private var selectedRange: DateRange = .last14
    @State private var copied = false

    private var markdown: String {
        ReportGenerator.generateMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions,
            range: selectedRange
        )
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("复查前，把零散记录整理成一份可复制的摘要。")
                .font(.callout)
                .foregroundStyle(.secondary)
                .padding(.horizontal)
                .padding(.top)

            Picker("时间范围", selection: $selectedRange) {
                ForEach(DateRange.allCases) { range in
                    Text(range.title).tag(range)
                }
            }
            .pickerStyle(.segmented)
            .padding(.horizontal)

            ReportPreviewView(markdown: markdown)
                .padding(.horizontal)

            HStack {
                Button {
                    UIPasteboard.general.string = markdown
                    copied = true
                } label: {
                    Label(copied ? "已复制" : "Copy", systemImage: copied ? "checkmark" : "doc.on.doc")
                }
                .buttonStyle(.borderedProminent)

                ShareLink(item: markdown) {
                    Label("分享", systemImage: "square.and.arrow.up")
                }
                .buttonStyle(.bordered)

                Spacer()
            }
            .padding([.horizontal, .bottom])
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .navigationTitle("复查报告")
        .onChange(of: selectedRange) {
            copied = false
        }
    }
}

#Preview {
    NavigationStack {
        ReportView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, AppSettings.self], inMemory: true)
}

