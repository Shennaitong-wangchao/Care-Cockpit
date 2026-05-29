import SwiftData
import SwiftUI

struct TrendsView: View {
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]

    let range: DateRange

    private var summary: TrendSummary {
        TrendAggregator.aggregate(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            frictions: frictions,
            sleepSessions: sleepSessions,
            range: range
        )
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text("下面的趋势只根据你的个人记录生成，方便复诊时沟通和观察自己。如果记录不够多，趋势可能不太稳定。")
                    .font(.callout)
                    .foregroundStyle(.secondary)

                DailyScoreTrendChart(points: summary.dailyScores)
                SleepTrendChart(points: summary.sleep)
                AnxietyEpisodeTrendChart(points: summary.episodes)
                MedicationTrendChart(points: summary.medications)
                StudyFrictionTrendChart(points: summary.studyFrictions, topFrictionTypes: summary.topFrictionTypes)
            }
            .padding()
        }
        .background(Color(uiColor: .systemGroupedBackground))
    }
}

struct TrendMetricPoint: Identifiable {
    let id = UUID()
    let date: Date
    let name: String
    let value: Double
}

struct TrendCard<Content: View>: View {
    let title: String
    let explanation: String
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.headline)
                Text(explanation)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            content
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemGroupedBackground))
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
    }
}
