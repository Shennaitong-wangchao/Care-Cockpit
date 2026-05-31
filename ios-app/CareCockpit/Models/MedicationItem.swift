import Foundation
import SwiftData

// 药房菜单条目：用户正在吃的某种药（主数据），独立于每次用药事件 MedicationLog。
@Model
final class MedicationItem {
    @Attribute(.unique) var id: UUID
    var name: String
    var currentDose: String
    var note: String
    var isArchived: Bool
    var sortOrder: Int
    var createdAt: Date
    var updatedAt: Date?

    // 删除药条目时级联删除其全部用量历史。
    @Relationship(deleteRule: .cascade, inverse: \DoseChange.item)
    var doseChanges: [DoseChange]

    init(
        id: UUID = UUID(),
        name: String = "",
        currentDose: String = "",
        note: String = "",
        isArchived: Bool = false,
        sortOrder: Int = 0,
        createdAt: Date = Date(),
        updatedAt: Date? = Date(),
        doseChanges: [DoseChange] = []
    ) {
        self.id = id
        self.name = name
        self.currentDose = currentDose
        self.note = note
        self.isArchived = isArchived
        self.sortOrder = sortOrder
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.doseChanges = doseChanges
    }

    // 用量历史按时间升序，方便画时间线和比对。
    var sortedDoseHistory: [DoseChange] {
        doseChanges.sorted { $0.changedAt < $1.changedAt }
    }

    var firstDose: String? {
        sortedDoseHistory.first?.dose
    }

    // 把当前用量更新为新值，只有和最近一条历史不同才追加一条 DoseChange，避免重复存档。
    // 调用方需在同一 modelContext 内 insert 返回的 DoseChange（若非 nil）。
    @discardableResult
    func applyDose(_ newDose: String, at date: Date = Date()) -> DoseChange? {
        let trimmed = newDose.trimmingCharacters(in: .whitespacesAndNewlines)
        currentDose = trimmed
        updatedAt = date
        if let last = sortedDoseHistory.last, last.dose == trimmed {
            return nil
        }
        let change = DoseChange(dose: trimmed, changedAt: date, item: self)
        doseChanges.append(change)
        return change
    }
}

// 单次用量变更记录，实现“改用量即自动存档”，用来回看减药过程。
@Model
final class DoseChange {
    @Attribute(.unique) var id: UUID
    var dose: String
    var changedAt: Date
    var item: MedicationItem?

    init(
        id: UUID = UUID(),
        dose: String = "",
        changedAt: Date = Date(),
        item: MedicationItem? = nil
    ) {
        self.id = id
        self.dose = dose
        self.changedAt = changedAt
        self.item = item
    }
}

// 从剂量文本里解析数值，用来画减药趋势小折线图。无法识别数字时返回 nil（如“按医嘱”）。
enum DoseValueParser {
    static func value(from text: String) -> Double? {
        guard let match = text.firstMatch(of: /[0-9]+(?:\.[0-9]+)?/) else { return nil }
        return Double(match.0)
    }
}
