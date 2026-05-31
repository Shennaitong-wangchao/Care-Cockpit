import SwiftData
import SwiftUI

struct StudyFrictionListView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var logs: [StudyFrictionLog]
    @State private var showingForm = false

    var body: some View {
        List {
            Section {
                Text("启动困难不是道德问题，先看见卡住的位置。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if logs.isEmpty {
                EmptyStateView(
                    systemImage: "rectangle.and.pencil.and.ellipsis",
                    title: "暂无启动困难记录",
                    message: "卡住时，只记录一个最小下一步就够。"
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(logs, id: \.id) { log in
                    NavigationLink {
                        StudyFrictionDetailView(log: log)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(log.time.formatted(date: .abbreviated, time: .shortened))
                                .font(.headline)
                            Text("\(log.subject ?? "未填科目") · \(log.minimumNextStep)")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                    }
                }
                .onDelete(perform: delete)
            }
        }
        .navigationTitle("启动困难")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showingForm = true
                } label: {
                    Label("新增", systemImage: "plus")
                }
            }
        }
        .sheet(isPresented: $showingForm) {
            NavigationStack {
                // 把最近记录传入表单，供 A6 智能默认值（最小下一步取最近常用）。
                StudyFrictionFormView(recentLogs: logs)
            }
        }
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(logs[index])
        }
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("删除启动困难记录失败: \(error.localizedDescription)")
        }
    }
}

private struct StudyFrictionDetailView: View {
    let log: StudyFrictionLog
    @State private var showingEditForm = false

    var body: some View {
        Form {
            Section {
                Text("最小动作完成或没完成，都只是信息。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("任务") {
                LabeledContent("时间", value: log.time.formatted(date: .abbreviated, time: .shortened))
                LabeledContent("科目", value: log.subject ?? "未填写")
                LabeledContent("计划任务", value: log.plannedTask)
                LabeledContent("最小下一步", value: log.minimumNextStep)
                LabeledContent("完成最小步", value: log.completedMinimumStep ? "是" : "否")
            }

            Section("摩擦类型") {
                Text(log.frictionTypes.isEmpty ? "未记录" : log.frictionTypes.joined(separator: "、"))
                    .foregroundStyle(log.frictionTypes.isEmpty ? .secondary : .primary)
            }

            if !log.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(log.note)
                }
            }
        }
        .navigationTitle("启动摩擦详情")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                StudyFrictionFormView(existingLog: log)
            }
        }
    }
}
