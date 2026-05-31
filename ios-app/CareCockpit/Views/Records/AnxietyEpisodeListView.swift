import SwiftData
import SwiftUI

struct AnxietyEpisodeListView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @State private var showingForm = false

    var body: some View {
        List {
            Section {
                Text("焦虑发作时可以只点选，不需要打长字。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            if episodes.isEmpty {
                EmptyStateView(
                    systemImage: "waveform.path.ecg",
                    title: "暂无焦虑发作记录",
                    message: "需要时点几下就好，不必解释完整。"
                )
                .listRowBackground(Color.clear)
            } else {
                ForEach(episodes, id: \.id) { episode in
                    NavigationLink {
                        AnxietyEpisodeDetailView(episode: episode)
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(episode.startTime.formatted(date: .abbreviated, time: .shortened))
                                .font(.headline)
                            Text("强度 \(episode.intensity)/10 · \(summary(episode.triggers))")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .onDelete(perform: delete)
            }
        }
        .navigationTitle("焦虑发作")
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
                AnxietyEpisodeFormView()
            }
        }
    }

    private func summary(_ values: [String]) -> String {
        values.isEmpty ? "未记录触发因素" : values.prefix(3).joined(separator: "、")
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets {
            modelContext.delete(episodes[index])
        }
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("删除焦虑发作记录失败: \(error.localizedDescription)")
        }
    }
}

private struct AnxietyEpisodeDetailView: View {
    let episode: AnxietyEpisode
    @State private var showingEditForm = false

    var body: some View {
        Form {
            Section {
                Text("这条记录帮助复查沟通，不代表诊断。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("时间与强度") {
                LabeledContent("开始", value: episode.startTime.formatted(date: .abbreviated, time: .shortened))
                if let endTime = episode.endTime {
                    LabeledContent("结束", value: endTime.formatted(date: .abbreviated, time: .shortened))
                }
                LabeledContent("强度", value: "\(episode.intensity)/10")
                LabeledContent("是否记录服药", value: episode.medicationTaken ? "是" : "否")
            }

            tagSection("症状", values: episode.symptoms)
            tagSection("触发因素", values: episode.triggers)
            tagSection("缓解方式", values: episode.copingActions)

            if !episode.tags.isEmpty {
                tagSection("标签", values: episode.tags)
            }

            if !episode.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Section("备注") {
                    Text(episode.note)
                }
            }
        }
        .navigationTitle("发作详情")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("编辑") {
                    showingEditForm = true
                }
            }
        }
        .sheet(isPresented: $showingEditForm) {
            NavigationStack {
                AnxietyEpisodeFormView(existingEpisode: episode)
            }
        }
    }

    private func tagSection(_ title: String, values: [String]) -> some View {
        Section(title) {
            Text(values.isEmpty ? "未记录" : values.joined(separator: "、"))
                .foregroundStyle(values.isEmpty ? .secondary : .primary)
        }
    }
}
