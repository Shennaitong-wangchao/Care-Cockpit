import SwiftData
import SwiftUI

struct WeeklyReviewView: View {
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]

    private var markdown: String {
        WeeklyReviewGenerator.generateMarkdown(
            episodes: episodes,
            medications: medications,
            checkIns: checkIns,
            frictions: frictions
        )
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("每周看一眼整体状态，不用天天盯着分数看。")
                    .font(.callout)
                    .foregroundStyle(.secondary)

                ReportPreviewView(markdown: markdown)
                    .frame(minHeight: 420)

                ShareLink(item: markdown) {
                    Label("分享周回顾文本", systemImage: "square.and.arrow.up")
                }
                .buttonStyle(.bordered)
            }
            .padding()
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .navigationTitle("周回顾")
    }
}

#Preview {
    NavigationStack {
        WeeklyReviewView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self], inMemory: true)
}
