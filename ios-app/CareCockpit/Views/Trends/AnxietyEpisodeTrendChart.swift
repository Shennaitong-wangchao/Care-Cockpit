import Charts
import SwiftUI

struct AnxietyEpisodeTrendChart: View {
    let points: [EpisodeTrendPoint]

    private var metricPoints: [TrendMetricPoint] {
        points.flatMap { point in
            [
                TrendMetricPoint(date: point.date, name: "次数", value: Double(point.count)),
                TrendMetricPoint(date: point.date, name: "最高强度", value: Double(point.maxIntensity))
            ]
        }
    }

    var body: some View {
        TrendCard(
            title: "焦虑发作趋势",
            explanation: "显示每日记录次数和当天记录到的最高强度，不代表诊断。"
        ) {
            if points.allSatisfy({ $0.count == 0 && $0.maxIntensity == 0 }) {
                EmptyStateView(systemImage: "waveform.path.ecg", title: "暂无焦虑发作数据", message: "有记录后，这里会显示每日变化。")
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

