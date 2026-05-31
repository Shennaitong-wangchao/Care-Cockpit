import Charts
import SwiftData
import SwiftUI

// 药房菜单：管理“我正在吃的药”，记用药时可直接点选；点开单个药可回看减药时间线。
struct PharmacyMenuView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \MedicationItem.sortOrder) private var items: [MedicationItem]
    @State private var showingForm = false
    @State private var itemPendingDeletion: MedicationItem?

    private var activeItems: [MedicationItem] {
        items.filter { !$0.isArchived }
    }

    private var archivedItems: [MedicationItem] {
        items.filter { $0.isArchived }
    }

    var body: some View {
        List {
            Section {
                Text("减药是慢慢来的事，能记录下来就已经在往前走了。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if activeItems.isEmpty && archivedItems.isEmpty {
                EmptyStateView(
                    systemImage: "cross.case",
                    title: "还没有添加药物",
                    message: "把正在吃的药加进来，记用药时就能直接点选，用量变化也会自动留存。"
                )
                .listRowBackground(Color.clear)
            } else {
                if !activeItems.isEmpty {
                    Section("正在吃的药") {
                        ForEach(activeItems, id: \.id) { item in
                            itemRow(item)
                        }
                    }
                }
                if !archivedItems.isEmpty {
                    Section("已停用") {
                        ForEach(archivedItems, id: \.id) { item in
                            itemRow(item)
                        }
                    }
                }
            }
        }
        .navigationTitle("我的药")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showingForm = true
                } label: {
                    Label("添加药物", systemImage: "plus")
                }
            }
        }
        .sheet(isPresented: $showingForm) {
            NavigationStack {
                MedicationItemFormView(nextSortOrder: (items.map(\.sortOrder).max() ?? -1) + 1)
            }
        }
        .alert("删除这个药物？", isPresented: Binding(
            get: { itemPendingDeletion != nil },
            set: { if !$0 { itemPendingDeletion = nil } }
        )) {
            Button("取消", role: .cancel) { itemPendingDeletion = nil }
            Button("删除", role: .destructive) {
                if let item = itemPendingDeletion {
                    delete(item)
                }
                itemPendingDeletion = nil
            }
        } message: {
            Text("删除会连同这个药的全部用量历史一起移除，无法恢复。如果只是停药，建议改用“标记为已停用”，历史会保留。")
        }
    }

    private func itemRow(_ item: MedicationItem) -> some View {
        NavigationLink {
            MedicationItemDetailView(item: item)
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                Text(item.name.isEmpty ? "未命名药物" : item.name)
                    .font(.headline)
                Text(doseSummary(item))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .swipeActions(edge: .trailing) {
            Button(role: .destructive) {
                itemPendingDeletion = item
            } label: {
                Label("删除", systemImage: "trash")
            }
            Button {
                toggleArchive(item)
            } label: {
                Label(item.isArchived ? "恢复" : "停用", systemImage: item.isArchived ? "arrow.uturn.backward" : "archivebox")
            }
            .tint(.orange)
        }
    }

    private func doseSummary(_ item: MedicationItem) -> String {
        let dose = item.currentDose.isEmpty ? "未填用量" : item.currentDose
        if let first = item.firstDose, first != item.currentDose {
            return "当前 \(dose) · 起始 \(first)"
        }
        return "当前 \(dose)"
    }

    private func toggleArchive(_ item: MedicationItem) {
        item.isArchived.toggle()
        item.updatedAt = Date()
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("标记药物停用状态失败: \(error.localizedDescription)")
        }
    }

    private func delete(_ item: MedicationItem) {
        modelContext.delete(item)
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("删除药物失败: \(error.localizedDescription)")
        }
    }
}

// 单个药详情：当前用量 + 减药比对 + 用量变化时间线。
private struct MedicationItemDetailView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext
    @Bindable var item: MedicationItem
    @State private var showingEditForm = false
    @State private var showingDeleteConfirmation = false

    private var history: [DoseChange] {
        item.sortedDoseHistory
    }

    // 能解析出数值的用量历史点，用于画减药趋势。少于 2 个点不画图。
    private var chartPoints: [(date: Date, value: Double)] {
        history.compactMap { change in
            guard let value = DoseValueParser.value(from: change.dose) else { return nil }
            return (change.changedAt, value)
        }
    }

    var body: some View {
        Form {
            Section {
                Text("这里只记录你和医生商量后的用量变化，本身不构成任何加减药建议。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("当前") {
                LabeledContent("药物", value: item.name.isEmpty ? "未命名" : item.name)
                LabeledContent("当前用量", value: item.currentDose.isEmpty ? "未填" : item.currentDose)
                if let first = item.firstDose, first != item.currentDose {
                    LabeledContent("起始用量", value: first)
                }
                if item.isArchived {
                    LabeledContent("状态", value: "已停用")
                }
            }

            if !item.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(item.note)
                }
            }

            Section("用量变化") {
                if history.isEmpty {
                    Text("还没有用量变化记录。在药房菜单里调整用量时，会自动记下来。")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                } else {
                    if chartPoints.count >= 2 {
                        doseTrendChart
                    }
                    ForEach(Array(history.enumerated()), id: \.element.id) { index, change in
                        doseChangeRow(change, previous: index > 0 ? history[index - 1] : nil)
                    }
                }
            }

            Section {
                Button {
                    item.isArchived.toggle()
                    item.updatedAt = Date()
                    do {
                        try modelContext.saveWithFeedback()
                    } catch {
                        print("标记药物停用状态失败: \(error.localizedDescription)")
                    }
                } label: {
                    Label(item.isArchived ? "恢复为正在吃" : "标记为已停用", systemImage: item.isArchived ? "arrow.uturn.backward" : "archivebox")
                }
                Button(role: .destructive) {
                    showingDeleteConfirmation = true
                } label: {
                    Label("删除这个药物", systemImage: "trash")
                }
            } footer: {
                Text("停用会保留用量历史，方便以后回看；删除会连同历史一起移除，无法恢复。")
            }
        }
        .navigationTitle(item.name.isEmpty ? "药物详情" : item.name)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                MedicationItemFormView(existingItem: item)
            }
        }
        .alert("删除这个药物？", isPresented: $showingDeleteConfirmation) {
            Button("取消", role: .cancel) {}
            Button("删除", role: .destructive) {
                modelContext.delete(item)
                do {
                    try modelContext.saveWithFeedback()
                } catch {
                    print("删除药物失败: \(error.localizedDescription)")
                }
                dismiss()
            }
        } message: {
            Text("删除会连同这个药的全部用量历史一起移除，无法恢复。如果只是停药，建议改用“标记为已停用”。")
        }
    }

    private var doseTrendChart: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("用量趋势")
                .font(.footnote)
                .foregroundStyle(.secondary)
            Chart(chartPoints, id: \.date) { point in
                LineMark(
                    x: .value("时间", point.date),
                    y: .value("用量", point.value)
                )
                .interpolationMethod(.monotone)
                PointMark(
                    x: .value("时间", point.date),
                    y: .value("用量", point.value)
                )
            }
            .chartYScale(domain: .automatic(includesZero: true))
            .frame(height: 140)
            Text("折线按用量里的数字绘制，仅供直观回看，不代表用药建议。")
                .font(.caption2)
                .foregroundStyle(.tertiary)
        }
        .padding(.vertical, 4)
    }

    private func doseChangeRow(_ change: DoseChange, previous: DoseChange?) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(change.dose.isEmpty ? "未填" : change.dose)
                    .font(.headline)
                if let previous, previous.dose != change.dose {
                    Image(systemName: "arrow.right")
                        .font(.caption)
                        .foregroundStyle(.tertiary)
                        .accessibilityHidden(true)
                    Text("由 \(previous.dose) 调整")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
            Text(change.changedAt.formatted(date: .abbreviated, time: .shortened))
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
        .padding(.vertical, 2)
    }
}

struct MedicationItemFormView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var modelContext

    private let existingItem: MedicationItem?
    private let nextSortOrder: Int

    @State private var name: String
    @State private var currentDose: String
    @State private var note: String
    @State private var isArchived: Bool

    init(existingItem: MedicationItem? = nil, nextSortOrder: Int = 0) {
        self.existingItem = existingItem
        self.nextSortOrder = nextSortOrder
        _name = State(initialValue: existingItem?.name ?? "")
        _currentDose = State(initialValue: existingItem?.currentDose ?? "")
        _note = State(initialValue: existingItem?.note ?? "")
        _isArchived = State(initialValue: existingItem?.isArchived ?? false)
    }

    var body: some View {
        Form {
            Section {
                Text("药房菜单只是帮你记下吃的药和用量，方便记录和复查，不替代任何医疗建议。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("药物") {
                TextField("药物名称，例如 劳拉西泮", text: $name)
                    .textInputAutocapitalization(.never)
                TextField("当前用量，例如 1片 / 半片 / 0.5片", text: $currentDose)
                if existingItem != nil {
                    Text("改了用量保存后，会自动记一条用量变化，方便回看减药过程。")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }

            Section("备注") {
                TextEditor(text: $note)
                    .frame(minHeight: 80)
                    .overlay(alignment: .topLeading) {
                        if note.isEmpty {
                            Text("可选：服用时间、医生叮嘱等")
                                .foregroundStyle(.tertiary)
                                .padding(.top, 8)
                                .padding(.leading, 5)
                                .allowsHitTesting(false)
                        }
                    }
            }

            if existingItem != nil {
                Section {
                    Toggle("标记为已停用", isOn: $isArchived)
                    Text("停用后仍保留用量历史，不会删除记录。")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .navigationTitle(existingItem == nil ? "添加药物" : "编辑药物")
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("取消") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") { save() }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
    }

    private func save() {
        let now = Date()
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedDose = currentDose.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)

        if let existingItem {
            existingItem.name = trimmedName
            existingItem.note = trimmedNote
            existingItem.isArchived = isArchived
            existingItem.updatedAt = now
            // 用量变了就自动存一条历史；没变则只更新其它字段。
            if let change = existingItem.applyDose(trimmedDose, at: now) {
                modelContext.insert(change)
            }
        } else {
            let item = MedicationItem(
                name: trimmedName,
                currentDose: trimmedDose,
                note: trimmedNote,
                isArchived: isArchived,
                sortOrder: nextSortOrder,
                createdAt: now,
                updatedAt: now
            )
            modelContext.insert(item)
            // 新建时把首个用量作为历史起点。
            if !trimmedDose.isEmpty {
                let change = DoseChange(dose: trimmedDose, changedAt: now, item: item)
                item.doseChanges.append(change)
                modelContext.insert(change)
            }
        }

        do {
            try modelContext.saveWithFeedback()
            dismiss()
        } catch {
            print("保存药物失败: \(error.localizedDescription)")
        }
    }
}

#Preview {
    NavigationStack {
        PharmacyMenuView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}


