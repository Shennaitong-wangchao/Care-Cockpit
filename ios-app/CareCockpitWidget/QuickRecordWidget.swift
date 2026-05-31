import WidgetKit
import SwiftUI

// A4 主屏快记 Widget（WS-4.3）。
// 一屏放几个快记入口，点哪个就深链打开 App 对应表单的草稿（不静默落库，守 A3/A5 契约）。
// 用 Link + widgetURL 投递 carecockpit://open/<deeplink>，宿主 App 的 onOpenURL 接管路由。

struct QuickRecordEntry: TimelineEntry {
    let date: Date
}

struct QuickRecordProvider: TimelineProvider {
    func placeholder(in context: Context) -> QuickRecordEntry {
        QuickRecordEntry(date: Date())
    }

    func getSnapshot(in context: Context, completion: @escaping (QuickRecordEntry) -> Void) {
        completion(QuickRecordEntry(date: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<QuickRecordEntry>) -> Void) {
        // 纯静态入口，无需刷新数据；给一个 entry，策略 never（不联网、不拉数据，守 R1/R3）。
        let timeline = Timeline(entries: [QuickRecordEntry(date: Date())], policy: .never)
        completion(timeline)
    }
}

struct QuickRecordWidget: Widget {
    let kind = "CareCockpitQuickRecordWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: QuickRecordProvider()) { entry in
            QuickRecordWidgetView(entry: entry)
                .containerBackground(.fill.tertiary, for: .widget)
        }
        .configurationDisplayName("快速记一笔")
        .description("一键打开焦虑发作、用药或今日状态的记录，回 App 确认后保存。")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct QuickRecordWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: QuickRecordEntry

    var body: some View {
        switch family {
        case .systemSmall:
            // 小尺寸：整块就是「记一次发作」，点哪都进发作表单（最常用入口）。
            Link(destination: DeepLink.newAnxietyEpisode.url) {
                tile(title: "记一次发作", systemImage: "waveform.path.ecg", tint: .orange)
            }
        default:
            // 中尺寸：三个并排入口，分别深链发作 / 用药 / 今日状态。
            HStack(spacing: 10) {
                Link(destination: DeepLink.newAnxietyEpisode.url) {
                    tile(title: "发作", systemImage: "waveform.path.ecg", tint: .orange)
                }
                Link(destination: DeepLink.newMedicationLog.url) {
                    tile(title: "用药", systemImage: "pills", tint: .teal)
                }
                Link(destination: DeepLink.newDailyCheckIn.url) {
                    tile(title: "今日状态", systemImage: "calendar", tint: .blue)
                }
            }
        }
    }

    private func tile(title: String, systemImage: String, tint: Color) -> some View {
        VStack(spacing: 8) {
            Image(systemName: systemImage)
                .font(.title2)
                .foregroundStyle(tint)
            Text(title)
                .font(.callout.weight(.semibold))
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.8)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(8)
        .background(tint.opacity(0.12))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}
