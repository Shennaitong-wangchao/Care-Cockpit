import Charts
import SwiftUI

struct SleepTrendChart: View {
    let points: [SleepTrendPoint]

    private var durationPoints: [TrendMetricPoint] {
        points.flatMap { point in
            [
                TrendMetricPoint(date: point.date, name: "每日总睡眠", value: point.totalSleepHours),
                TrendMetricPoint(date: point.date, name: "白天睡眠", value: point.daytimeSleepHours)
            ]
        }
    }

    private var scorePoints: [TrendMetricPoint] {
        points.flatMap { point in
            [
                TrendMetricPoint(date: point.date, name: "平均睡眠质量", value: point.averageSleepQuality),
                TrendMetricPoint(date: point.date, name: "平均醒后精力", value: point.averageWakeEnergy)
            ]
        }
    }

    var body: some View {
        TrendCard(
            title: "睡眠趋势",
            explanation: "睡眠趋势仅基于个人记录，用于观察状态变化和复查沟通。记录不足时，趋势可能不稳定。"
        ) {
            if points.allSatisfy({ $0.sessionCount == 0 }) {
                EmptyStateView(systemImage: "moon.zzz", title: "暂无睡眠记录", message: "夜间睡眠、午睡和补觉都可以记在这里。")
            } else {
                Chart(durationPoints) { point in
                    BarMark(
                        x: .value("日期", point.date, unit: .day),
                        y: .value("小时", point.value)
                    )
                    .foregroundStyle(by: .value("类型", point.name))
                }
                .frame(height: 180)

                Chart(points) { point in
                    LineMark(
                        x: .value("日期", point.date, unit: .day),
                        y: .value("片段数", point.sessionCount)
                    )
                    .symbol(Circle())
                }
                .frame(height: 120)

                Chart(scorePoints) { point in
                    LineMark(
                        x: .value("日期", point.date, unit: .day),
                        y: .value("分数", point.value)
                    )
                    .foregroundStyle(by: .value("指标", point.name))
                    .symbol(Circle())
                }
                .chartYScale(domain: 0...10)
                .frame(height: 160)
            }
        }
    }
}
