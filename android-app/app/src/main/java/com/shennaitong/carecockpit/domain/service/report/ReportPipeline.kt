package com.shennaitong.carecockpit.domain.service.report

// AD4 导出管线核心抽象：把报告拆成一组「节」(ReportSection)，管线只负责按顺序串联渲染。
// 新增受众/格式只需增删 section 配置，不改主干（对应 iOS ReportSection / ReportPipeline）。
//
// 设计要点：
// - 每个 section 是纯函数 render(context) -> List<String>，无 IO、无平台依赖，可单测。
// - section 自己决定是否输出（数据不足时返回空 → 管线跳过该节，不留空标题）。
// - 默认管线（defaultSections）逐节拼出与旧 ReportGenerator 逐字节一致的复查包，保证老测试通过。
interface ReportSection {
    // 节标识，便于调试与按受众过滤（不参与渲染文案）。
    val id: String

    // 渲染本节的所有行（不含末尾空行，空行由管线统一插入）。返回空表示本节不出现。
    fun render(context: ReportContext): List<String>
}

// 报告管线：按给定 section 顺序渲染，节与节之间插入一个空行（对应旧实现里每节后的 lines.add("")）。
class ReportPipeline(private val sections: List<ReportSection>) {

    // 串联渲染：跳过返回空的 section；非空 section 之间用单个空行分隔，与旧逐行拼接的版式一致。
    fun render(context: ReportContext): String {
        val blocks = sections
            .map { it.render(context) }
            .filter { it.isNotEmpty() }
        val lines = mutableListOf<String>()
        blocks.forEachIndexed { index, block ->
            if (index > 0) lines.add("")
            lines.addAll(block)
        }
        return lines.joinToString("\n")
    }
}
