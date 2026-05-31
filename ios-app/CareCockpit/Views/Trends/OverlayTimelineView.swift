import Charts
import SwiftData
import SwiftUI

// MARK: - OverlayTimelineView（B1 叠合时间轴）
// 睡眠条 / 发作点 / 用药点 / 每日状态色带叠放在同一条时间轴上，可切 7/14/30 天（B4 自定义区间也走这个切换）。
// 纯展示，绝不连因果（R6）——只把各类记录按日摆在同一轴上，关联交给用户自己看。
// 实现：多张子图共享同一段 x 轴日期域（同轴对齐），复用 Swift Charts。
struct OverlayTimelineView: View {
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]

    // B1 自带 7/14/30 切换，独立于复查包的时间范围（B4 自定义区间能力下沉到这里）。
    @State private var range: DateRange = .last7

    private var timeline: OverlayTimeline {
        OverlayTimelineAggregator.build(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            sleepSessions: sleepSessions,
            range: range
        )
    }

    private var xDomain: ClosedRange<Date> {
        let start = range.startDate()
        let end = Calendar.current.startOfDay(for: Date())
        return start...max(start, end)
    }

    var body: some View {
        TrendCard(
            title: "叠合时间轴",
            explanation: "把睡眠、发作、用药和每日状态摆在同一条时间轴上，方便你自己观察。这里只摆事实，不替你下结论。"
        ) {
            Picker("时间范围", selection: $range) {
                ForEach(DateRange.allCases) { option in
                    Text(option.title).tag(option)
                }
            }
            .pickerStyle(.segmented)

            if timeline.isEmpty {
                EmptyStateView(
                    systemImage: "chart.bar.doc.horizontal",
                    title: "暂无可叠合的记录",
                    message: "记录一些睡眠、发作或用药后，这里会把它们摆到同一条时间轴上。"
                )
            } else {
                sleepChart
                stateChart
                eventChart
                legend
            }
        }
    }

    // MARK: 睡眠条（小时）
    private var sleepChart: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("睡眠（小时）")
                .font(.caption)
                .foregroundStyle(.secondary)
            Chart(timeline.days) { day in
                BarMark(
                    x: .value("日期", day.date, unit: .day),
                    y: .value("睡眠小时", day.sleepHours)
                )
                .foregroundStyle(Color.blue.opacity(0.55))
            }
            .chartXScale(domain: xDomain)
            .chartYScale(domain: 0...timeline.sleepAxisMax)
            .chartXAxis(.hidden)
            .frame(height: 110)
        }
    }

    // MARK: 每日状态色带（焦虑分 0-10）
    private var stateChart: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("每日焦虑状态（0-10）")
                .font(.caption)
                .foregroundStyle(.secondary)
            Chart(timeline.days) { day in
                if let score = day.anxietyScore {
                    BarMark(
                        x: .value("日期", day.date, unit: .day),
                        y: .value("焦虑分", score)
                    )
                    .foregroundStyle(stateColor(score))
                }
            }
            .chartXScale(domain: xDomain)
            .chartYScale(domain: 0...10)
            .chartXAxis(.hidden)
            .frame(height: 90)
        }
    }

    // MARK: 发作点 / 用药点（同一事件泳道）
    private var eventChart: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("发作与用药")
                .font(.caption)
                .foregroundStyle(.secondary)
            Chart(timeline.days) { day in
                if day.hasEpisode {
                    PointMark(
                        x: .value("日期", day.date, unit: .day),
                        y: .value("类型", "发作")
                    )
                    .symbol(.circle)
                    .symbolSize(eventSymbolSize(day.episodeCount))
                    .foregroundStyle(Color.orange)
                }
                if day.hasMedication {
                    PointMark(
                        x: .value("日期", day.date, unit: .day),
                        y: .value("类型", "用药")
                    )
                    .symbol(.square)
                    .symbolSize(eventSymbolSize(day.medicationCount))
                    .foregroundStyle(Color.teal)
                }
            }
            .chartXScale(domain: xDomain)
            .frame(height: 90)
        }
    }

    private var legend: some View {
        HStack(spacing: 14) {
            legendItem(color: .blue.opacity(0.55), label: "睡眠")
            legendItem(color: .orange, label: "发作")
            legendItem(color: .teal, label: "用药")
            legendItem(color: stateColor(8), label: "焦虑偏高")
        }
        .font(.caption2)
        .foregroundStyle(.secondary)
    }

    private func legendItem(color: Color, label: String) -> some View {
        HStack(spacing: 4) {
            Circle().fill(color).frame(width: 8, height: 8)
            Text(label)
        }
    }

    // 状态色带配色：分数越高越偏暖色。纯视觉提示，不报警、不驱动行为（R8）。
    private func stateColor(_ score: Int) -> Color {
        switch score {
        case ..<4: return Color.green.opacity(0.5)
        case 4..<7: return Color.yellow.opacity(0.6)
        default: return Color.orange.opacity(0.7)
        }
    }

    // 事件点大小随当日次数略增，给出「这天更密」的直观感受，但不分级报警。
    private func eventSymbolSize(_ count: Int) -> Double {
        80 + Double(min(count, 5)) * 30
    }
}
