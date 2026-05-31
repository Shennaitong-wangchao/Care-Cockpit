import Foundation
import SwiftData

// 安全计划增强（服务 D5）：把原本单一的 SafetyPlanDTO 拆成多张可独立编辑的卡片。
// 每张卡有标题、正文，可挂触发场景标签做分组，并按 sortOrder 排序。
// 完全本地存储；备份需含 SafetyCard（旧备份无则由现有单计划迁移，迁移逻辑在 UI/Service 层）。
@Model
final class SafetyCard {
    @Attribute(.unique) var id: UUID
    var title: String
    var content: String
    // 触发场景标签用私有 JSON 列存储 + 计算属性暴露，缺失即取 []（向后兼容旧库/旧备份）。
    // 声明级默认值是 SwiftData 轻量迁移给旧 store 补列的依据，不能只靠 init 默认值。
    private var triggerTagsJSON: String = "[]"
    var sortOrder: Int
    var createdAt: Date
    var updatedAt: Date?

    // 触发场景标签（如「考试前」「睡不着」），用户自由文本，不预设语义。
    var triggerTags: [String] {
        get { StringArrayCoding.decode(triggerTagsJSON) }
        set { triggerTagsJSON = StringArrayCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        title: String = "",
        content: String = "",
        triggerTags: [String] = [],
        sortOrder: Int = 0,
        createdAt: Date = Date(),
        updatedAt: Date? = Date()
    ) {
        self.id = id
        self.title = title
        self.content = content
        self.triggerTagsJSON = StringArrayCoding.encode(triggerTags)
        self.sortOrder = sortOrder
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
