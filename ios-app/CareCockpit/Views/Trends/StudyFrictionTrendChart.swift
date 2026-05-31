import Charts
import SwiftUI

struct StudyFrictionTrendChart: View {
    let points: [StudyFrictionTrendPoint]
    let topFrictionTypes: [(String, Int)]

    var body: some View {
        TrendCard(
            title: "学习启动摩擦趋势",
            explanation: "显示每日启动困难记录次数和常见摩擦标签，帮助复盘启动卡点。"
        ) {
            if points.allSatisfy({ $0.count == 0 }) && topFrictionTypes.isEmpty {
                EmptyStateView(systemImage: "rectangle.and.pencil.and.ellipsis", title: "暂无启动摩擦数据", message: "记录后，这里会显示每日次数和高频标签。")
            } else {
                VStack(alignment: .leading, spacing: 14) {
                    Chart(points) { point in
                        BarMark(
                            x: .value("日期", point.date),
                            y: .value("次数", point.count)
                        )
                        .foregroundStyle(.purple.opacity(0.65))
                    }
                    .frame(height: 170)

                    if !topFrictionTypes.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            Text("高频摩擦 Top 3")
                                .font(.subheadline.weight(.semibold))
                            ForEach(topFrictionTypes, id: \.0) { item in
                                Text("\(item.0)：\(item.1) 次")
                                    .font(.callout)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

