import WidgetKit
import SwiftUI

// WS-4.3 Widget extension 入口（A4 主屏快记 + D2 危机 Widget）。
// 这是独立 target，与主 App 通过深链（carecockpit://open/...）解耦：
// Widget 不依赖主 App 的 SwiftData / ViewModel，只共享极轻量的 DeepLink 定义（见 project.yml sources）。
// 能力缺失（用户没添加 Widget）完全不影响主 App 构建与运行（R12）。
@main
struct CareCockpitWidgetBundle: WidgetBundle {
    var body: some Widget {
        QuickRecordWidget()   // A4
        CrisisWidget()        // D2（守 R7）
    }
}
