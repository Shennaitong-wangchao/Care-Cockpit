import SwiftData
import SwiftUI
import UniformTypeIdentifiers

struct BackupRestoreView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]
    @Query(sort: \MedicationItem.sortOrder) private var medicationItems: [MedicationItem]
    // v6 新模型：纳入备份导出/导入，保证 D5/D6/C4 数据随备份往返。
    @Query(sort: \SafetyCard.sortOrder) private var safetyCards: [SafetyCard]
    @Query private var emergencyInfoCards: [EmergencyInfoCard]
    @Query private var exportProfiles: [ExportProfile]

    @State private var backupFileURL: URL?
    @State private var isImporting = false
    @State private var pendingBackup: CareCockpitBackupDTO?
    @State private var pendingPreflight: BackupImportPreflight?
    @State private var showingImportPreview = false
    @State private var statusMessage: String?
    @State private var errorMessage: String?

    var body: some View {
        Section {
            Text(AppConstants.backupPrivacyNotice)
                .font(.footnote)
                .foregroundStyle(.secondary)

            Button {
                exportBackup()
            } label: {
                Label("导出完整备份", systemImage: "externaldrive")
            }

            if let backupFileURL {
                ShareLink(item: backupFileURL) {
                    Label("分享备份文件", systemImage: "square.and.arrow.up")
                }
            }

            Button {
                isImporting = true
            } label: {
                Label("从备份导入", systemImage: "folder.badge.plus")
            }

            if let statusMessage {
                Text(statusMessage)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        } header: {
            Text("数据备份与恢复")
        }
        .fileImporter(
            isPresented: $isImporting,
            allowedContentTypes: [.json],
            allowsMultipleSelection: false
        ) { result in
            handleImportResult(result)
        }
        .sheet(isPresented: $showingImportPreview) {
            if let pendingBackup, let pendingPreflight {
                ImportPreviewView(
                    backup: pendingBackup,
                    preflight: pendingPreflight,
                    mergeImport: { applyBackup(pendingBackup, mode: .merge) },
                    replaceImport: { applyBackup(pendingBackup, mode: .replace) }
                )
            }
        }
        .alert("备份处理失败", isPresented: Binding(
            get: { errorMessage != nil },
            set: { if !$0 { errorMessage = nil } }
        )) {
            Button("知道了", role: .cancel) {}
        } message: {
            Text(errorMessage ?? "确认一下文件格式再试。")
        }
    }

    private func exportBackup() {
        do {
            let backup = BackupExportService.makeBackup(
                checkIns: checkIns,
                episodes: episodes,
                medications: medications,
                frictions: frictions,
                sleepSessions: sleepSessions,
                medicationItems: medicationItems,
                settings: settings.first,
                safetyPlan: SafetyPlanStore.load(),
                reminderSettings: ReminderSettingsStore.load(),
                safetyCards: safetyCards,
                emergencyInfoCards: emergencyInfoCards,
                exportProfiles: exportProfiles
            )
            backupFileURL = try BackupExportService.writeBackupFile(backup)
            statusMessage = "备份已经生成，可以分享了。"
        } catch {
            errorMessage = "导出失败了：\(error.localizedDescription)"
        }
    }

    private func handleImportResult(_ result: Result<[URL], Error>) {
        do {
            guard let url = try result.get().first else { return }
            let needsStopAccessing = url.startAccessingSecurityScopedResource()
            defer {
                if needsStopAccessing {
                    url.stopAccessingSecurityScopedResource()
                }
            }
            let data = try Data(contentsOf: url)
            pendingBackup = try BackupImportService.decodeBackup(from: data)
            if let pendingBackup {
                pendingPreflight = BackupImportService.preflight(
                    pendingBackup,
                    existingCheckIns: checkIns,
                    existingEpisodes: episodes,
                    existingMedications: medications,
                    existingFrictions: frictions,
                    existingSleepSessions: sleepSessions,
                    existingMedicationItems: medicationItems
                )
            }
            showingImportPreview = true
        } catch {
            errorMessage = "导入失败了：\(error.localizedDescription)"
        }
    }

    private func applyBackup(_ backup: CareCockpitBackupDTO, mode: BackupImportMode) {
        do {
            try BackupImportService.apply(
                backup,
                mode: mode,
                modelContext: modelContext,
                existingCheckIns: checkIns,
                existingEpisodes: episodes,
                existingMedications: medications,
                existingFrictions: frictions,
                existingSleepSessions: sleepSessions,
                existingMedicationItems: medicationItems,
                existingSettings: settings,
                existingSafetyCards: safetyCards,
                existingEmergencyInfoCards: emergencyInfoCards,
                existingExportProfiles: exportProfiles,
                allowAppLock: AppLockManager.canUseDeviceAuthentication(),
                saveSafetyPlan: { SafetyPlanStore.save($0) },
                saveReminderSettings: { ReminderSettingsStore.save($0) }
            )
            statusMessage = mode == .merge ? "合并导入完成了。" : "替换导入完成了。"
        } catch {
            errorMessage = "导入失败：\(error.localizedDescription)"
        }
    }
}
