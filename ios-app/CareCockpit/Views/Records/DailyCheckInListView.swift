import SwiftData
import SwiftUI

struct DailyCheckInListView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @State private var showingForm = false

    var body: some View {
        List {
            Section {
                Text("每天只需要一条轻量记录，帮助复查时看见整体趋势。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if checkIns.isEmpty {
                EmptyStateView(
                    systemImage: "calendar.badge.plus",
                    title: "暂无每日状态记录",
                    message: "先记录一条睡眠、精力和焦虑状态。"
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(checkIns, id: \.id) { checkIn in
                    NavigationLink {
                        DailyCheckInDetailView(checkIn: checkIn)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(checkIn.date.formatted(date: .abbreviated, time: .omitted))
                                .font(.headline)
                            Text("焦虑 \(checkIn.anxietyScore)/10 · 精力 \(checkIn.energyScore)/10 · 昨夜大致睡眠 \(checkIn.sleepHours, specifier: "%.1f")h")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .onDelete(perform: delete)
            }
        }
        .navigationTitle("每日状态")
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
                // 把最近状态传入表单，供 A6 智能默认值（各分数取最近均值）。
                DailyCheckInFormView(recentCheckIns: checkIns)
            }
        }
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(checkIns[index])
        }
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("删除每日状态记录失败: \(error.localizedDescription)")
        }
    }
}

private struct DailyCheckInDetailView: View {
    let checkIn: DailyCheckIn
    @State private var showingEditForm = false

    var body: some View {
        Form {
            Section {
                Text("这是一条状态快照，不是评价。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("状态") {
                LabeledContent("日期", value: checkIn.date.formatted(date: .abbreviated, time: .omitted))
                LabeledContent("心情", value: "\(checkIn.moodScore)/10")
                LabeledContent("焦虑", value: "\(checkIn.anxietyScore)/10")
                LabeledContent("精力", value: "\(checkIn.energyScore)/10")
                LabeledContent("启动困难", value: "\(checkIn.startupDifficulty)/10")
            }

            Section("昨夜大致睡眠与身体") {
                LabeledContent("昨夜大致睡眠", value: String(format: "%.1f 小时", checkIn.sleepHours))
                LabeledContent("睡眠质量", value: "\(checkIn.sleepQuality)/10")
                Text("更详细的夜间睡眠、午睡和白天补觉，请在睡眠记录中填写。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                if let bodyStatus = checkIn.bodyStatus, !bodyStatus.isEmpty {
                    LabeledContent("身体状态", value: bodyStatus)
                }
            }

            if !checkIn.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(checkIn.note)
                }
            }
        }
        .navigationTitle("状态详情")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                DailyCheckInFormView(existingCheckIn: checkIn)
            }
        }
    }
}
