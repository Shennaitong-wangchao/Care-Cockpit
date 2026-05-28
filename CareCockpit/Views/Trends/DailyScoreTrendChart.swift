import Charts
import SwiftUI

struct DailyScoreTrendChart: View {
    let points: [DailyTrendPoint]

    private var scorePoints: [TrendMetricPoint] {
        points.flatMap { point in
            [
                point.anxietyScore.map { TrendMetricPoint(date: point.date, name: "焦虑", value: $0) },
                point.energyScore.map { TrendMetricPoint(date: point.date, name: "精力", value: $0) },
                point.startupDifficulty.map { TrendMetricPoint(date: point.date, name: "启动困难", value: $0) }
            ].compactMap { $0 }
        }
    }

    var body: some View {
        TrendCard(
            title: "每日状态趋势",
            explanation: "分数趋势仅基于你的记录，用于观察和复查沟通。"
        ) {
            if scorePoints.isEmpty && points.allSatisfy({ $0.sleepHours == nil }) {
                EmptyStateView(systemImage: "chart.line.uptrend.xyaxis", title: "暂无每日状态数据", message: "记录几天后，这里会显示变化。")
            } else {
                VStack(alignment: .leading, spacing: 16) {
                    if !scorePoints.isEmpty {
                        Chart(scorePoints) { point in
                            LineMark(
                                x: .value("日期", point.date),
                                y: .value("分数", point.value)
                            )
                            .foregroundStyle(by: .value("项目", point.name))
                            PointMark(
                                x: .value("日期", point.date),
                                y: .value("分数", point.value)
                            )
                            .foregroundStyle(by: .value("项目", point.name))
                        }
                        .chartYScale(domain: 0...10)
                        .frame(height: 210)
                    }

                    let sleepPoints = points.compactMap { point in
                        point.sleepHours.map { TrendMetricPoint(date: point.date, name: "睡眠时长", value: $0) }
                    }
                    if !sleepPoints.isEmpty {
                        Chart(sleepPoints) { point in
                            BarMark(
                                x: .value("日期", point.date),
                                y: .value("小时", point.value)
                            )
                            .foregroundStyle(.blue.opacity(0.65))
                        }
                        .chartYScale(domain: 0...24)
                        .frame(height: 150)
                    }
                }
            }
        }
    }
}

