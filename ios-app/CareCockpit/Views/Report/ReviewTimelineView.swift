import SwiftUI

// C5 复查时间线视图：用药变更 + 发作 + 复查节点的纵向时间线（最近在上）。
// 纯展示，事件类型用图标区分；底部一句话说明「先后不代表因果」（R6）。
struct ReviewTimelineView: View {
    let events: [ReviewTimelineEvent]

    var body: some View {
        VStack(alignment: .leading, spacing: Spacing.md) {
            if events.isEmpty {
                EmptyStateView(
                    systemImage: "calendar.day.timeline.left",
                    title: "暂无时间线事件",
                    message: "有发作、用药变更或设置复查日期后，这里会按时间排好。"
                )
            } else {
                ForEach(events) { event in
                    HStack(alignment: .top, spacing: Spacing.md) {
                        VStack(spacing: 0) {
                            Image(systemName: event.kind.systemImage)
                                .font(.callout)
                                .foregroundStyle(tint(for: event.kind))
                                .frame(width: 28, height: 28)
                                .background(tint(for: event.kind).opacity(0.14))
                                .clipShape(Circle())
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            HStack {
                                Text(event.kind.label)
                                    .font(.subheadline.weight(.medium))
                                Spacer()
                                Text(event.date.formatted(date: .abbreviated, time: .shortened))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Text(event.title)
                                .font(.callout)
                            if !event.detail.isEmpty {
                                Text(event.detail)
                                    .font(.footnote)
                                    .foregroundStyle(.secondary)
                            }
                        }
                    }
                    .padding(Spacing.md)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(uiColor: .secondarySystemGroupedBackground))
                    .clipShape(RoundedRectangle(cornerRadius: DesignTokens.CornerRadius.sm, style: .continuous))
                }

                Text("时间线只摆事实，先后顺序不代表因果。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private func tint(for kind: ReviewTimelineEventKind) -> Color {
        switch kind {
        case .doseChange: return DesignTokens.Colors.Light.accent
        case .episode: return DesignTokens.Colors.notice
        case .doctorVisit: return DesignTokens.Colors.success
        }
    }
}
