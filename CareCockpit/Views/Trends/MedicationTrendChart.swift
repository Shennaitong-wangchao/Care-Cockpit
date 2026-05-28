import Charts
import SwiftUI

struct MedicationTrendChart: View {
    let points: [MedicationTrendPoint]

    private var metricPoints: [TrendMetricPoint] {
        points.flatMap { point in
            [
                TrendMetricPoint(date: point.date, name: "用药次数", value: Double(point.count)),
                TrendMetricPoint(date: point.date, name: "平均镇静", value: point.averageSedation)
            ]
        }
    }

    var body: some View {
        TrendCard(
            title: "用药记录趋势",
            explanation: "只显示按日记录次数和镇静程度，不提供任何用药调整建议。"
        ) {
            if points.allSatisfy({ $0.count == 0 && $0.averageSedation == 0 }) {
                EmptyStateView(systemImage: "pills", title: "暂无用药记录数据", message: "记录后，这里会显示每日用药次数和镇静程度。")
            } else {
                Chart(metricPoints) { point in
                    LineMark(
                        x: .value("日期", point.date),
                        y: .value("数值", point.value)
                    )
                    .foregroundStyle(by: .value("项目", point.name))
                    PointMark(
                        x: .value("日期", point.date),
                        y: .value("数值", point.value)
                    )
                    .foregroundStyle(by: .value("项目", point.name))
                }
                .chartYScale(domain: 0...10)
                .frame(height: 210)
            }
        }
    }
}

