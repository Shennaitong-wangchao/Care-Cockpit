import SwiftData
import SwiftUI

struct TrendsView: View {
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]

    let range: DateRange
    // B2/B5 卡片「和医生聊聊」转介出口回调（R7）；父视图可跳到复查包/安全计划。
    var onTalkToDoctor: (() -> Void)?

    // B6：按标签筛选趋势。空集合表示不筛选，看全部。
    @State private var selectedTags: Set<String> = []

    // 三类带 tags 的记录按选中标签过滤（OR 语义）；睡眠/摩擦无 tags，不参与筛选维度但跟随展示。
    private var filteredCheckIns: [DailyCheckIn] {
        TagFilterService.filter(checkIns, selected: selectedTags, tags: \.tags)
    }
    private var filteredEpisodes: [AnxietyEpisode] {
        TagFilterService.filter(episodes, selected: selectedTags, tags: \.tags)
    }
    private var filteredMedications: [MedicationLog] {
        TagFilterService.filter(medications, selected: selectedTags, tags: \.tags)
    }

    // 全部可选标签（汇总三类记录的去重标签，按频次排序）。
    private var availableTags: [String] {
        TagFilterService.collectAll(checkIns: checkIns, episodes: episodes, medications: medications)
    }

    private var summary: TrendSummary {
        TrendAggregator.aggregate(
            checkIns: filteredCheckIns,
            episodes: filteredEpisodes,
            medications: filteredMedications,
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

                // B2/B3/B5/B7 洞察区块：无卡片时自动不显示（InsightCardsView 内部判空）。
                InsightCardsView(onTalkToDoctor: onTalkToDoctor)

                // B1 叠合时间轴（自带 7/14/30 切换）。
                OverlayTimelineView()

                // B6 标签筛选条：有标签才显示。
                tagFilterSection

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

    @ViewBuilder
    private var tagFilterSection: some View {
        if !availableTags.isEmpty {
            TrendCard(
                title: "按标签筛选",
                explanation: "标签是你自己加的，点选后下面的趋势只算带这些标签的记录。标签随你怎么用，没有预设含义。"
            ) {
                MultiSelectChipGroup(options: availableTags, selected: $selectedTags)
                if !selectedTags.isEmpty {
                    Button {
                        selectedTags.removeAll()
                    } label: {
                        Label("清除筛选", systemImage: "xmark.circle")
                            .font(.footnote)
                    }
                    .buttonStyle(.borderless)
                }
            }
        }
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
