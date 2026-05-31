import Foundation

// 安全卡片排序与迁移逻辑（服务 D5）：纯函数集合，便于单测。
// 负责：按 sortOrder 稳定排序、按触发场景标签分组、把旧的单一 SafetyPlanDTO 迁移成多张 SafetyCard。
enum SafetyCardOrganizer {

    // 按 sortOrder 升序稳定排序；sortOrder 相同则按 createdAt 升序，保证顺序确定、可测。
    static func sorted(_ cards: [SafetyCard]) -> [SafetyCard] {
        cards.sorted { lhs, rhs in
            if lhs.sortOrder != rhs.sortOrder {
                return lhs.sortOrder < rhs.sortOrder
            }
            return lhs.createdAt < rhs.createdAt
        }
    }

    // 一个触发场景分组：标签名 + 该标签下的卡片（已排序）。
    struct Group: Equatable {
        let tag: String
        let cards: [SafetyCard]
    }

    // 用于「未打标签」卡片的分组名。
    static let untaggedGroupName = "未分类"

    // 按触发场景标签分组：一张卡可能有多个标签，会出现在多个组里；无标签的归入「未分类」。
    // 组内卡片按 sorted 规则排序；组之间按标签首次出现顺序（未分类永远排最后），保证稳定可测。
    static func grouped(_ cards: [SafetyCard]) -> [Group] {
        let ordered = sorted(cards)
        var groupOrder: [String] = []
        var buckets: [String: [SafetyCard]] = [:]

        for card in ordered {
            let tags = card.triggerTags.isEmpty ? [untaggedGroupName] : card.triggerTags
            for tag in tags {
                if buckets[tag] == nil {
                    buckets[tag] = []
                    groupOrder.append(tag)
                }
                buckets[tag]?.append(card)
            }
        }

        // 未分类组永远排在最后，方便用户先看带场景的卡片。
        let sortedKeys = groupOrder.sorted { lhs, rhs in
            if lhs == untaggedGroupName { return false }
            if rhs == untaggedGroupName { return true }
            return false // 其余保持首次出现顺序（sorted 是稳定排序）
        }

        return sortedKeys.map { Group(tag: $0, cards: buckets[$0] ?? []) }
    }

    // 把旧的单一 SafetyPlanDTO 迁移成多张 SafetyCard。
    // 仅当用户尚无任何 SafetyCard 时执行（避免重复迁移），且只迁移非空字段，空计划返回 []。
    static func migrate(from plan: SafetyPlanDTO, existingCards: [SafetyCard]) -> [SafetyCard] {
        guard existingCards.isEmpty, !plan.isEmpty else { return [] }

        // 字段 → (卡片标题, 触发场景标签) 的映射；按这里的顺序生成 sortOrder。
        // 标签用于在新界面里按场景归类，文案保持中性、不提建议（守 R5/R7）。
        let entries: [(title: String, content: String, tags: [String])] = [
            ("焦虑发作时我需要的帮助", plan.neededHelpDuringAnxiety, ["焦虑发作"]),
            ("对我有效的安抚方式", plan.helpfulCalmingActions, ["焦虑发作"]),
            ("我不希望别人怎么做", plan.unwantedActions, ["焦虑发作"]),
            ("需要立刻求助的情况", plan.urgentContactSignals, ["紧急求助"]),
            ("呼吸 / grounding 步骤", plan.groundingSteps, ["平复情绪"]),
            ("我的安全句子", plan.safetySentence, ["平复情绪"]),
            ("医生 / 医院备注", plan.doctorOrHospitalNote, ["就医信息"])
        ]

        var cards: [SafetyCard] = []
        var order = 0
        for entry in entries {
            let trimmed = entry.content.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { continue }
            cards.append(
                SafetyCard(
                    title: entry.title,
                    content: trimmed,
                    triggerTags: entry.tags,
                    sortOrder: order
                )
            )
            order += 1
        }
        return cards
    }
}
