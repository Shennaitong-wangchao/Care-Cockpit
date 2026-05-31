import Foundation

// MARK: - TagFilterService（B6 标签与自由探索）
// 标签是用户自由文本，不预设语义（契约 §B6）。本服务只做：
//   ① 从各类记录里汇总去重出现过的标签（供筛选 UI 列选项）；
//   ② 按选中标签集合过滤记录（任一命中即保留，OR 语义）。
// 纯函数、无 IO，便于单测。标签匹配在 trim 后做大小写不敏感比较，避免「 焦虑」「焦虑」被当成两个。

enum TagFilterService {
    // 规范化：去首尾空白。用于收集与匹配的统一口径。
    static func normalize(_ tag: String) -> String {
        tag.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    // 汇总一组标签数组里所有非空标签，去重后按出现频次降序、同频按字典序升序返回。
    // 频次高的标签更可能是用户常用切片维度，排前面方便点选。
    static func collect(_ tagLists: [[String]]) -> [String] {
        var counts: [String: Int] = [:]
        for list in tagLists {
            // 单条记录内同名标签只算一次，避免一条记录重复标签虚增频次。
            var seenInRecord: Set<String> = []
            for raw in list {
                let tag = normalize(raw)
                guard !tag.isEmpty else { continue }
                guard seenInRecord.insert(tag).inserted else { continue }
                counts[tag, default: 0] += 1
            }
        }
        return counts.sorted { lhs, rhs in
            if lhs.value != rhs.value { return lhs.value > rhs.value }
            return lhs.key < rhs.key
        }
        .map(\.key)
    }

    // 便捷重载：直接从三类带 tags 的记录汇总全部标签。
    static func collectAll(
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog]
    ) -> [String] {
        collect(checkIns.map(\.tags) + episodes.map(\.tags) + medications.map(\.tags))
    }

    // 某条记录的标签集合是否命中筛选（OR 语义：选中标签里任一出现即命中）。
    // selected 为空表示不筛选，全部命中。
    static func matches(recordTags: [String], selected: Set<String>) -> Bool {
        guard !selected.isEmpty else { return true }
        let normalizedRecord = Set(recordTags.map(normalize).filter { !$0.isEmpty })
        let normalizedSelected = Set(selected.map(normalize).filter { !$0.isEmpty })
        return !normalizedRecord.isDisjoint(with: normalizedSelected)
    }

    // 泛型过滤：按记录的标签取值闭包筛选。selected 为空时原样返回。
    static func filter<T>(
        _ records: [T],
        selected: Set<String>,
        tags: (T) -> [String]
    ) -> [T] {
        guard !selected.isEmpty else { return records }
        return records.filter { matches(recordTags: tags($0), selected: selected) }
    }
}
