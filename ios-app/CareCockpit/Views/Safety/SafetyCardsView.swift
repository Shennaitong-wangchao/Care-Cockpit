import SwiftData
import SwiftUI

// 安全计划增强界面（服务 D5）：多张可独立编辑的安全卡片，按触发场景分组。
// 首次进入若用户还没有任何卡片，会把旧的单一 SafetyPlanDTO 自动迁移过来（向后兼容）。
struct SafetyCardsView: View {
    @Environment(\.modelContext) private var modelContext
    @Query private var cards: [SafetyCard]

    @State private var editingCard: SafetyCard?
    @State private var didAttemptMigration = false

    private var groups: [SafetyCardOrganizer.Group] {
        SafetyCardOrganizer.grouped(cards)
    }

    var body: some View {
        List {
            Section {
                Text("安全计划是你提前给自己写的应急小卡片，按场景分组，随手就能改。只存在本机，不是医疗建议。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if cards.isEmpty {
                Section {
                    EmptyStateView(
                        systemImage: "lifepreserver",
                        title: "还没有安全卡片",
                        message: "新建一张卡片，写下焦虑发作时对你有用的提醒。"
                    )
                }
            } else {
                ForEach(groups, id: \.tag) { group in
                    Section(group.tag) {
                        ForEach(group.cards) { card in
                            Button {
                                editingCard = card
                            } label: {
                                cardRow(card)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
        .navigationTitle("安全计划")
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    addCard()
                } label: {
                    Label("新建卡片", systemImage: "plus")
                }
            }
        }
        .sheet(item: $editingCard) { card in
            NavigationStack {
                SafetyCardEditView(card: card)
            }
        }
        .onAppear(perform: migrateLegacyPlanIfNeeded)
    }

    private func cardRow(_ card: SafetyCard) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(card.title.isEmpty ? "未命名卡片" : card.title)
                .font(.headline)
            if !card.content.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Text(card.content)
                    .font(.callout)
                    .foregroundStyle(.secondary)
                    .lineLimit(3)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
    }

    // 新建空卡片，sortOrder 排在现有卡片之后，立即进入编辑。
    private func addCard() {
        let nextOrder = (cards.map(\.sortOrder).max() ?? -1) + 1
        let card = SafetyCard(title: "", content: "", sortOrder: nextOrder)
        modelContext.insert(card)
        editingCard = card
    }

    // 首次进入且用户无卡片时，迁移旧的单一 SafetyPlanDTO。didAttemptMigration 防重复。
    private func migrateLegacyPlanIfNeeded() {
        guard !didAttemptMigration else { return }
        didAttemptMigration = true
        guard cards.isEmpty else { return }

        let legacyPlan = SafetyPlanStore.load()
        let migrated = SafetyCardOrganizer.migrate(from: legacyPlan, existingCards: cards)
        guard !migrated.isEmpty else { return }
        migrated.forEach(modelContext.insert)
    }
}

// 单张安全卡片编辑。空卡片在关闭时若仍为空则删除，避免留下空壳。
struct SafetyCardEditView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.dismiss) private var dismiss
    @Bindable var card: SafetyCard

    @State private var tagInput = ""

    // 常用触发场景预设，用户也可自由加标签（不预设语义，自由文本）。
    private let presetTags = ["焦虑发作", "紧急求助", "平复情绪", "睡不着", "就医信息", "考试前"]

    private var selectedTags: Binding<Set<String>> {
        Binding(
            get: { Set(card.triggerTags) },
            set: { card.triggerTags = Array($0) }
        )
    }

    var body: some View {
        Form {
            Section("标题") {
                TextField("比如：焦虑发作时提醒自己", text: $card.title)
            }
            Section("内容") {
                TextField("写下对你有用的提醒、步骤或一句话", text: $card.content, axis: .vertical)
                    .lineLimit(3...10)
            }
            Section("触发场景") {
                MultiSelectChipGroup(options: presetTags + extraTags, selected: selectedTags)
                HStack {
                    TextField("自定义场景标签", text: $tagInput)
                    Button("添加") { addCustomTag() }
                        .disabled(tagInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
        .navigationTitle("编辑卡片")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("完成") {
                    card.updatedAt = Date()
                    dismiss()
                }
            }
            ToolbarItem(placement: .destructiveAction) {
                Button("删除", role: .destructive) {
                    modelContext.delete(card)
                    dismiss()
                }
            }
        }
        .onDisappear(perform: cleanupIfEmpty)
    }

    // 用户已选但不在预设里的标签，补进选项里以便展示选中态。
    private var extraTags: [String] {
        card.triggerTags.filter { !presetTags.contains($0) }
    }

    private func addCustomTag() {
        let trimmed = tagInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        var tags = card.triggerTags
        if !tags.contains(trimmed) {
            tags.append(trimmed)
            card.triggerTags = tags
        }
        tagInput = ""
    }

    // 标题和内容都空的卡片在关闭时删除，避免留空壳。
    private func cleanupIfEmpty() {
        let titleEmpty = card.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let contentEmpty = card.content.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        if titleEmpty && contentEmpty {
            modelContext.delete(card)
        }
    }
}

#Preview {
    NavigationStack {
        SafetyCardsView()
    }
    .modelContainer(for: [SafetyCard.self], inMemory: true)
}
