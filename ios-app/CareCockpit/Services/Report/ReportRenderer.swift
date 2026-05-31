import Foundation

// AD4 管线「渲染」阶段 + 编排入口：把选好的数据 + 受众布局拼成最终 Markdown。
// 各 section 间用空行分隔；顶部固定 H1 标题（保持既有测试对 "# Care Cockpit 复查包" 的断言）。
enum ReportRenderer {
    static func render(
        sections: [ReportSection],
        context: ReportRenderContext
    ) -> String {
        var blocks: [String] = ["# Care Cockpit 复查包", ""]
        let included = sections.filter { $0.isIncluded(in: context) }
        for (index, section) in included.enumerated() {
            blocks.append(contentsOf: section.render(in: context))
            // section 之间补一个空行；最后一个 section 后不补，保持与旧输出风格一致。
            if index < included.count - 1 {
                blocks.append("")
            }
        }
        return blocks.joined(separator: "\n")
    }
}
