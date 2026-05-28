import SwiftData
import SwiftUI

struct SettingsView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]

    @State private var emergencyContactName = ""
    @State private var emergencyContactPhone = ""
    @State private var doctorNote = ""
    @State private var showingClearConfirmation = false

    private var exportText: String {
        JSONExportService.export(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            frictions: frictions,
            settings: settings.first
        )
    }

    var body: some View {
        Form {
            Section {
                Text("当前版本所有数据仅保存在本机，不联网、不上传、不统计。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            } header: {
                Text("隐私")
            }

            Section {
                SafetyBanner(
                    text: "本 App 不提供诊断、处方、加减药建议。如出现呼吸困难、意识混乱、叫不醒、强烈自伤冲动等情况，请立即联系家人、医生或急救。",
                    style: .urgent
                )
            } header: {
                Text("医疗安全")
            }

            Section("紧急信息") {
                TextField("家属/紧急联系人姓名", text: $emergencyContactName)
                    .onChange(of: emergencyContactName) { saveSettings() }
                TextField("紧急联系人电话", text: $emergencyContactPhone)
                    .keyboardType(.phonePad)
                    .onChange(of: emergencyContactPhone) { saveSettings() }
                TextField("医生复查备注", text: $doctorNote, axis: .vertical)
                    .lineLimit(2...5)
                    .onChange(of: doctorNote) { saveSettings() }
            }

            Section("数据") {
                ShareLink(item: exportText) {
                    Label("导出全部数据为 JSON", systemImage: "square.and.arrow.up")
                }

                Button(role: .destructive) {
                    showingClearConfirmation = true
                } label: {
                    Label("清空全部数据", systemImage: "trash")
                }
            }
        }
        .navigationTitle("设置")
        .onAppear(perform: loadSettings)
        .alert("确认清空全部数据？", isPresented: $showingClearConfirmation) {
            Button("取消", role: .cancel) {}
            Button("清空", role: .destructive) {
                clearAllData()
            }
        } message: {
            Text("这会删除所有记录，并清空紧急联系人和复查备注。此操作不能撤销。")
        }
    }

    private func loadSettings() {
        let current = ensureSettings()
        emergencyContactName = current.emergencyContactName ?? ""
        emergencyContactPhone = current.emergencyContactPhone ?? ""
        doctorNote = current.doctorNote ?? ""
    }

    private func saveSettings() {
        let current = ensureSettings()
        current.emergencyContactName = emergencyContactName.trimmedOrNil
        current.emergencyContactPhone = emergencyContactPhone.trimmedOrNil
        current.doctorNote = doctorNote.trimmedOrNil
        current.updatedAt = Date()
        try? modelContext.save()
    }

    private func clearAllData() {
        checkIns.forEach(modelContext.delete)
        episodes.forEach(modelContext.delete)
        medications.forEach(modelContext.delete)
        frictions.forEach(modelContext.delete)

        let current = ensureSettings()
        current.emergencyContactName = nil
        current.emergencyContactPhone = nil
        current.doctorNote = nil
        current.hasAcceptedDisclaimer = true
        current.updatedAt = Date()

        emergencyContactName = ""
        emergencyContactPhone = ""
        doctorNote = ""

        try? modelContext.save()
    }

    @discardableResult
    private func ensureSettings() -> AppSettings {
        if let current = settings.first {
            return current
        }
        let created = AppSettings(hasAcceptedDisclaimer: true)
        modelContext.insert(created)
        try? modelContext.save()
        return created
    }
}

private extension String {
    var trimmedOrNil: String? {
        let value = trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? nil : value
    }
}

#Preview {
    NavigationStack {
        SettingsView()
    }
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, StudyFrictionLog.self, AppSettings.self], inMemory: true)
}

