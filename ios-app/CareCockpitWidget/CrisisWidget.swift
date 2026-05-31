import WidgetKit
import SwiftUI

// D2 危机 Widget（WS-4.3，守 R7）。
// 桌面/锁屏不解锁就能一键直达危机界面（急救 + 紧急联系人 + 安全计划）。
// Widget 本身不拨号、不展示个人急救信息（避免锁屏泄露隐私，守 R2）：
// 只做「最显眼的一扇门」，点开后由主 App 的 CrisisView 承接（复用 Wave 3 内容）。
// 深链 carecockpit://open/crisis → onOpenURL → AppRouter → 全屏 CrisisView。

struct CrisisEntry: TimelineEntry {
    let date: Date
}

struct CrisisProvider: TimelineProvider {
    func placeholder(in context: Context) -> CrisisEntry {
        CrisisEntry(date: Date())
    }

    func getSnapshot(in context: Context, completion: @escaping (CrisisEntry) -> Void) {
        completion(CrisisEntry(date: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<CrisisEntry>) -> Void) {
        // 静态入口，永不联网刷新（R1/R3）。
        completion(Timeline(entries: [CrisisEntry(date: Date())], policy: .never))
    }
}

struct CrisisWidget: Widget {
    let kind = "CareCockpitCrisisWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: CrisisProvider()) { entry in
            CrisisWidgetView(entry: entry)
                .containerBackground(DesignTokens.Colors.error.opacity(0.12), for: .widget)
                // 整块深链到危机界面：哪儿点都直达，最少操作（D4）。
                .widgetURL(DeepLink.crisis.url)
        }
        .configurationDisplayName("需要帮助")
        .description("一键直达求助界面：急救号码、紧急联系人和你的安全计划。")
        // 桌面小/中 + 锁屏圆形/方形/横条，锁屏不解锁即可触达（R7）。
        .supportedFamilies([
            .systemSmall,
            .systemMedium,
            .accessoryCircular,
            .accessoryRectangular,
            .accessoryInline
        ])
    }
}

struct CrisisWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: CrisisEntry

    var body: some View {
        switch family {
        case .accessoryInline:
            Label("需要帮助", systemImage: "lifepreserver.fill")
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                Image(systemName: "lifepreserver.fill")
                    .font(.title2)
            }
        case .accessoryRectangular:
            HStack(spacing: 6) {
                Image(systemName: "lifepreserver.fill")
                    .font(.title3)
                VStack(alignment: .leading, spacing: 1) {
                    Text("需要帮助")
                        .font(.headline)
                    Text("一键直达求助")
                        .font(.caption2)
                }
            }
        default:
            // 桌面尺寸：大字、高对比、单一动作（D4）。
            VStack(spacing: 10) {
                Image(systemName: "lifepreserver.fill")
                    .font(.largeTitle)
                    .foregroundStyle(DesignTokens.Colors.error)
                Text("需要帮助")
                    .font(.title3.weight(.bold))
                if family != .systemSmall {
                    Text("急救 · 紧急联系人 · 安全计划")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(8)
        }
    }
}
