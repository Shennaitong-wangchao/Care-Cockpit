import SwiftData
import SwiftUI

struct MedicationLogListView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \MedicationLog.time, order: .reverse) private var logs: [MedicationLog]
    @State private var showingForm = false

    var body: some View {
        List {
            Section {
                SafetyBanner(
                    text: "这里只记录用药情况，不能替你决定加药、减药或停药。用药调整一定要问医生。",
                    style: .medication
                )
                .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
            }

            Section {
                NavigationLink {
                    PharmacyMenuView()
                } label: {
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("我的药")
                                .font(.headline)
                            Text("管理在吃的药，记录时直接点选，回看减药过程")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: "cross.case")
                            .foregroundStyle(Color.accentColor)
                    }
                }
            }

            if logs.isEmpty {
                EmptyStateView(
                    systemImage: "pills",
                    title: "暂无用药记录",
                    message: "只记录事实，不在这里做调整决定。"
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(logs, id: \.id) { log in
                    NavigationLink {
                        MedicationLogDetailView(log: log)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(log.time.formatted(date: .abbreviated, time: .shortened))
                                .font(.headline)
                            Text("\(displayName(log.medicineName)) · \(log.doseText) · 镇静 \(log.sedationLevel)/10")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .onDelete(perform: delete)
            }
        }
        .navigationTitle("用药记录")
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
                // 把最近用药传入表单，供 A6 智能默认值（药名/剂量取上次、原因按时段）。
                MedicationLogFormView(recentLogs: logs)
            }
        }
    }

    private func displayName(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "未填写药名" : value
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(logs[index])
        }
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("删除用药记录失败: \(error.localizedDescription)")
        }
    }
}

private struct MedicationLogDetailView: View {
    let log: MedicationLog
    @State private var showingEditForm = false

    var body: some View {
        Form {
            Section {
                SafetyBanner(
                    text: "这里只记录用药情况，不能替你决定加药、减药或停药。用药调整一定要问医生。",
                    style: .medication
                )
            }

            Section("用药") {
                LabeledContent("时间", value: log.time.formatted(date: .abbreviated, time: .shortened))
                LabeledContent("药物", value: log.medicineName.isEmpty ? "未填写" : log.medicineName)
                LabeledContent("剂量", value: log.doseText)
                LabeledContent("原因", value: log.reason)
                if let effectOnsetMinutes = log.effectOnsetMinutes {
                    LabeledContent("起效时间", value: "\(effectOnsetMinutes) 分钟")
                }
            }

            Section("药后状态") {
                LabeledContent("镇静程度", value: "\(log.sedationLevel)/10")
                if let duration = log.sedationDurationHours {
                    LabeledContent("镇静持续", value: String(format: "%.1f 小时", duration))
                }
                LabeledContent("副作用", value: log.sideEffects.isEmpty ? "未记录" : log.sideEffects.joined(separator: "、"))
            }

            if !log.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(log.note)
                }
            }
        }
        .navigationTitle("用药详情")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                MedicationLogFormView(existingLog: log)
            }
        }
    }
}
