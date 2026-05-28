import SwiftUI

struct ImportPreviewView: View {
    let backup: CareCockpitBackupDTO
    let mergeImport: () -> Void
    let replaceImport: () -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var showingReplaceConfirmation = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text("导入前请确认这是你信任的备份文件。备份文件可能包含个人健康与状态记录。")
                        .font(.callout)
                        .foregroundStyle(.secondary)
                }

                Section("备份信息") {
                    LabeledContent("应用", value: backup.appName)
                    LabeledContent("备份版本", value: "\(backup.backupVersion)")
                    LabeledContent("导出时间", value: backup.exportedAt.formatted(date: .abbreviated, time: .shortened))
                    LabeledContent("今日状态", value: "\(backup.dailyCheckIns.count) 条")
                    LabeledContent("焦虑发作", value: "\(backup.anxietyEpisodes.count) 条")
                    LabeledContent("用药记录", value: "\(backup.medicationLogs.count) 条")
                    LabeledContent("启动困难", value: "\(backup.studyFrictionLogs.count) 条")
                }

                Section {
                    Button {
                        mergeImport()
                        dismiss()
                    } label: {
                        Label("合并导入", systemImage: "plus.rectangle.on.folder")
                    }

                    Button(role: .destructive) {
                        showingReplaceConfirmation = true
                    } label: {
                        Label("替换导入", systemImage: "arrow.triangle.2.circlepath")
                    }
                } footer: {
                    Text("合并导入会保留现有数据，只加入备份中本机不存在的记录。替换导入会先清空当前本机记录。")
                }
            }
            .navigationTitle("导入预览")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") {
                        dismiss()
                    }
                }
            }
            .alert("确认替换导入？", isPresented: $showingReplaceConfirmation) {
                Button("取消", role: .cancel) {}
                Button("删除并导入", role: .destructive) {
                    replaceImport()
                    dismiss()
                }
            } message: {
                Text("这会删除当前本机所有记录，再导入备份数据。此操作不能撤销。")
            }
        }
    }
}

