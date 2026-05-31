import Charts
import SwiftUI

// C2 临床友好可视化：医生 30 秒视图。三块组合在一个可滚动卡片区里。
// 复用趋势自绘能力（Swift Charts），纯展示、不连因果（R6）。
struct ClinicalVisualizationView: View {
    let data: ClinicalVisualizationData

    var body: some View {
        VStack(alignment: .leading, spacing: Spacing.lg) {
            Text("下面几张图给医生快速看近况，只摆事实，不代表诊断。")
                .font(.footnote)
                .foregroundStyle(.secondary)

            episodeHeatCard
            doseTimelineCard
            sleepStateCard
        }
    }

    // MARK: - 发作频率热力（按日色块，颜色越深次数越多）
    private var episodeHeatCard: some View {
        TrendCard(
            title: "发作频率热力",
            explanation: "颜色越深，当天记录到的焦虑/惊恐发作越多。"
        ) {
            if data.heatCells.allSatisfy({ $0.count == 0 }) {
                EmptyStateView(systemImage: "square.grid.3x3", title: "暂无发作数据", message: "有记录后，这里会显示每天的发作密度。")
            } else {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 3), count: 7), spacing: 3) {
                    ForEach(data.heatCells) { cell in
                        RoundedRectangle(cornerRadius: 3)
                            .fill(heatColor(for: cell.count))
                            .frame(height: 22)
                            .overlay(
                                Text(cell.count > 0 ? "\(cell.count)" : "")
                                    .font(.system(size: 10, weight: .medium))
                                    .foregroundStyle(cell.count >= 2 ? .white : .secondary)
                            )
                            .accessibilityLabel("\(cell.date.formatted(date: .abbreviated, time: .omitted))：发作 \(cell.count) 次")
                    }
                }
            }
        }
    }

    private func heatColor(for count: Int) -> Color {
        switch count {
        case 0: return Color.secondary.opacity(0.10)
        case 1: return DesignTokens.Colors.notice.opacity(0.35)
        case 2: return DesignTokens.Colors.notice.opacity(0.6)
        default: return DesignTokens.Colors.error.opacity(0.75)
        }
    }

    // MARK: - 用药变更时间线（可解析数值的画折线，不可解析的只标点）
    private var doseTimelineCard: some View {
        TrendCard(
            title: "用药变更时间线",
            explanation: "每次用量调整的时间点；能识别数字的会连成线，方便看减药/加量过程。"
        ) {
            if data.doseTimeline.isEmpty {
                EmptyStateView(systemImage: "pills", title: "暂无用药变更", message: "在药房菜单调整用量后，这里会显示变化。")
            } else {
                VStack(alignment: .leading, spacing: Spacing.sm) {
                    let numeric = data.doseTimeline.filter { $0.doseValue != nil }
                    if numeric.count >= 2 {
                        Chart(numeric) { point in
                            LineMark(
                                x: .value("时间", point.changedAt),
                                y: .value("剂量", point.doseValue ?? 0)
                            )
                            PointMark(
                                x: .value("时间", point.changedAt),
                                y: .value("剂量", point.doseValue ?? 0)
                            )
                        }
                        .frame(height: 140)
                    }
                    ForEach(data.doseTimeline) { point in
                        HStack(spacing: Spacing.sm) {
                            Image(systemName: "pills")
                                .foregroundStyle(DesignTokens.Colors.Light.accent)
                            Text(point.changedAt.formatted(date: .abbreviated, time: .omitted))
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                            Text("\(point.medicineName) · \(point.doseText)")
                                .font(.footnote)
                        }
                    }
                }
            }
        }
    }

    // MARK: - 睡眠-状态对照缩略（睡眠时长 + 焦虑分双线）
    private var sleepStateCard: some View {
        TrendCard(
            title: "睡眠-状态对照",
            explanation: "睡眠时长与当天焦虑分放在一起看，是否相关请和医生聊聊。"
        ) {
            let points = data.sleepStateThumb.filter { $0.sleepHours > 0 || $0.anxietyScore != nil }
            if points.isEmpty {
                EmptyStateView(systemImage: "moon.zzz", title: "暂无睡眠/状态数据", message: "记录睡眠和每日状态后会显示对照。")
            } else {
                Chart {
                    ForEach(points) { point in
                        LineMark(
                            x: .value("日期", point.date),
                            y: .value("睡眠小时", point.sleepHours),
                            series: .value("项目", "睡眠小时")
                        )
                        .foregroundStyle(DesignTokens.Colors.Light.accent)
                    }
                    ForEach(points) { point in
                        if let anxiety = point.anxietyScore {
                            LineMark(
                                x: .value("日期", point.date),
                                y: .value("焦虑分", anxiety),
                                series: .value("项目", "焦虑分")
                            )
                            .foregroundStyle(DesignTokens.Colors.notice)
                        }
                    }
                }
                .chartForegroundStyleScale([
                    "睡眠小时": DesignTokens.Colors.Light.accent,
                    "焦虑分": DesignTokens.Colors.notice
                ])
                .frame(height: 180)
            }
        }
    }
}
