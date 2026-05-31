import SwiftUI

struct ImportPreviewView: View {
    let backup: CareCockpitBackupDTO
    let preflight: BackupImportPreflight
    let mergeImport: () -> Void
    let replaceImport: () -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var showingReplaceConfirmation = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text("导入前确认一下，这个备份文件是你信任的。\(AppConstants.backupPrivacyNotice)")
                        .font(.callout)
                        .foregroundStyle(.secondary)
                }

                Section("备份信息") {
                    LabeledContent("应用", value: preflight.metadata.appName)
                    LabeledContent("备份版本", value: "\(preflight.metadata.backupVersion)")
                    LabeledContent("Schema", value: "\(preflight.metadata.schemaVersion)")
                    LabeledContent("导出时间", value: preflight.metadata.exportedAt.formatted(date: .abbreviated, time: .shortened))
                    if let appBuildVersion = preflight.metadata.appBuildVersion {
                        LabeledContent("Build", value: appBuildVersion)
                    }
                    if let deviceName = preflight.metadata.deviceName {
                        LabeledContent("设备", value: deviceName)
                    }
                }

                Section("记录数量") {
                    LabeledContent("今日状态", value: "\(preflight.recordCounts.dailyCheckIns) 条")
                    LabeledContent("焦虑发作", value: "\(preflight.recordCounts.anxietyEpisodes) 条")
                    LabeledContent("用药记录", value: "\(preflight.recordCounts.medicationLogs) 条")
                    LabeledContent("启动困难", value: "\(preflight.recordCounts.studyFrictionLogs) 条")
                    LabeledContent("睡眠记录", value: "\(preflight.recordCounts.sleepSessions) 条")
                    LabeledContent("我的药", value: "\(preflight.recordCounts.medicationItems) 种")
                    LabeledContent("包含设置", value: preflight.hasSettings ? "是" : "否")
                    LabeledContent("包含示例数据", value: preflight.hasSampleData ? "是" : "否")
                    LabeledContent("可能重复", value: "\(preflight.totalPotentialDuplicates) 条")
                    if preflight.isUnsupportedVersion {
                        Text("这个备份版本暂不支持导入。")
                            .foregroundStyle(.red)
                    }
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
                    Text("合并导入会保留你现在的数据，只加上备份里没有的记录。替换导入会先清空现在的数据，再导入备份。")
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
                Text("这会删掉现在的所有记录，再导入备份。删了就回不来了。")
            }
        }
    }
}
