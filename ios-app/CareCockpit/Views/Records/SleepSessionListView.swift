import SwiftData
import SwiftUI

struct SleepSessionListView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sessions: [SleepSession]
    @State private var showingForm = false

    var body: some View {
        List {
            Section {
                Text("白天睡觉也算恢复，不是失败。先记录事实，不评价自己。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if sessions.isEmpty {
                EmptyStateView(
                    systemImage: "moon.zzz",
                    title: "暂无睡眠记录",
                    message: "夜间睡眠、午睡、药后睡眠和补觉都可以记在这里。"
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(sessions, id: \.id) { session in
                    NavigationLink {
                        SleepSessionDetailView(session: session)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(session.startTime.formatted(date: .abbreviated, time: .shortened))
                                .font(.headline)
                            Text("\(session.sleepType) · \(durationText(session)) · 醒来精力 \(session.wakeEnergy)/10")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .onDelete(perform: delete)
            }
        }
        .navigationTitle("睡眠记录")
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
                SleepSessionFormView()
            }
        }
    }

    private func durationText(_ session: SleepSession) -> String {
        guard let minutes = session.effectiveDurationMinutes else { return "未记录时长" }
        return "\(minutes / 60)小时\(minutes % 60)分"
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(sessions[index])
        }
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("删除睡眠记录失败: \(error.localizedDescription)")
        }
    }
}

private struct SleepSessionDetailView: View {
    let session: SleepSession
    @State private var showingEditForm = false

    var body: some View {
        Form {
            Section {
                Text("睡眠记录只供观察和复诊沟通参考，不是医学判断。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("时间") {
                LabeledContent("开始", value: session.startTime.formatted(date: .abbreviated, time: .shortened))
                if let endTime = session.endTime {
                    LabeledContent("结束", value: endTime.formatted(date: .abbreviated, time: .shortened))
                }
                LabeledContent("时长", value: durationText(session))
                LabeledContent("类型", value: session.sleepType)
            }

            Section("醒后状态") {
                LabeledContent("睡眠质量", value: "\(session.sleepQuality)/10")
                LabeledContent("醒来精力", value: "\(session.wakeEnergy)/10")
                LabeledContent("醒来情绪", value: "\(session.wakeMood)/10")
            }

            Section("关联") {
                LabeledContent("入睡前状态", value: listText(session.preSleepState))
                LabeledContent("醒来后状态", value: listText(session.afterWakeState))
                LabeledContent("与用药相关", value: session.relatedMedication ? "是" : "否")
                LabeledContent("与焦虑相关", value: session.relatedAnxiety ? "是" : "否")
                LabeledContent("与身体不适相关", value: session.relatedIllness ? "是" : "否")
            }

            if !session.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(session.note)
                }
            }
        }
        .navigationTitle("睡眠详情")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                SleepSessionFormView(existingSession: session)
            }
        }
    }

    private func durationText(_ session: SleepSession) -> String {
        guard let minutes = session.effectiveDurationMinutes else { return "未记录" }
        return "\(minutes / 60)小时\(minutes % 60)分"
    }

    private func listText(_ values: [String]) -> String {
        values.isEmpty ? "未记录" : values.joined(separator: "、")
    }
}

#Preview {
    NavigationStack {
        SleepSessionListView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
