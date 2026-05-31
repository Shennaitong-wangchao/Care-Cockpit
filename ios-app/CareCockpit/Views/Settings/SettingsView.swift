import SwiftData
import SwiftUI

struct SettingsView: View {
    @Environment(\.modelContext) private var modelContext
    @Query(sort: \AppSettings.createdAt) private var settings: [AppSettings]
    @Query(sort: \DailyCheckIn.date, order: .reverse) private var checkIns: [DailyCheckIn]
    @Query(sort: \AnxietyEpisode.startTime, order: .reverse) private var episodes: [AnxietyEpisode]
    @Query(sort: \MedicationLog.time, order: .reverse) private var medications: [MedicationLog]
    @Query(sort: \StudyFrictionLog.time, order: .reverse) private var frictions: [StudyFrictionLog]
    @Query(sort: \SleepSession.startTime, order: .reverse) private var sleepSessions: [SleepSession]

    @State private var emergencyContactName = ""
    @State private var emergencyContactPhone = ""
    @State private var doctorNote = ""
    @State private var isAppLockEnabled = false
    @State private var showingClearConfirmation = false
    @State private var showingAppLockUnavailable = false

    private var exportText: String {
        JSONExportService.export(
            checkIns: checkIns,
            episodes: episodes,
            medications: medications,
            frictions: frictions,
            sleepSessions: sleepSessions,
            settings: settings.first
        )
    }

    var body: some View {
        Form {
            Section {
                Text(AppConstants.privacyNote)
                    .font(.callout)
                    .foregroundStyle(.secondary)

                NavigationLink {
                    DataSourceView()
                } label: {
                    Label("数据来源与权限", systemImage: "externaldrive.badge.person.crop")
                }
                Text("查看睡眠数据的手动/导入占比，管理系统健康接入。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            } header: {
                Text("隐私")
            }

            Section {
                SafetyBanner(
                    text: "\(AppConstants.medicalBoundaryNotice) \(AppConstants.urgentHelpNotice)",
                    style: .urgent
                )
            } header: {
                Text("医疗安全")
            }

            Section("安全计划") {
                NavigationLink {
                    SafetyCardsView()
                } label: {
                    Label("安全计划卡片", systemImage: "lifepreserver")
                }
                NavigationLink {
                    EmergencyInfoCardView()
                } label: {
                    Label("离线急救信息卡", systemImage: "cross.case")
                }
                NavigationLink {
                    SafetyPlanView()
                } label: {
                    Label("旧版安全计划（单页）", systemImage: "doc.text")
                }
                Text("安全计划是你自定义的应急信息卡，只保存在本机。紧急时可从「今日」页顶部的「需要帮助」一键直达。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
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

            Section {
                Toggle("打开应用时需要验证", isOn: Binding(
                    get: { isAppLockEnabled },
                    set: { updateAppLock($0) }
                ))
                Text("开启后，下次打开会调用系统的 Face ID、Touch ID 或设备密码来验证。这里不会保存你的任何生物识别信息。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            } header: {
                Text("隐私保护")
            }

            Section("本地提醒") {
                NavigationLink {
                    ReminderSettingsView()
                } label: {
                    Label("设置每日/每周/复查前提醒", systemImage: "bell.badge")
                }
                Text("提醒默认是关着的，不会提醒你吃药，也不会根据分数给你医疗建议。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            BackupRestoreView()

            Section {
                Button {
                    SampleDataService.deleteSampleData(
                        modelContext: modelContext,
                        checkIns: checkIns,
                        episodes: episodes,
                        medications: medications,
                        frictions: frictions,
                        sleepSessions: sleepSessions
                    )
                    SampleDataService.insertSampleData(modelContext: modelContext)
                } label: {
                    Label("添加示例数据", systemImage: "plus.circle")
                }

                Button(role: .destructive) {
                    SampleDataService.deleteSampleData(
                        modelContext: modelContext,
                        checkIns: checkIns,
                        episodes: episodes,
                        medications: medications,
                        frictions: frictions,
                        sleepSessions: sleepSessions
                    )
                } label: {
                    Label("清除示例数据", systemImage: "trash.circle")
                }

                Text("示例数据会在备注中标记 \(SampleDataService.marker)，清除时只删除示例记录，不影响真实记录。")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            } header: {
                Text("开发与演示")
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
            Text("这会删掉所有记录，还有紧急联系人和复查备注。删了就回不来了。")
        }
        .alert("无法启用启动验证", isPresented: $showingAppLockUnavailable) {
            Button("知道了", role: .cancel) {}
        } message: {
            Text("这台设备还没设置 Face ID、Touch ID 或密码。设置好了之后就能开启了。")
        }
    }

    private func loadSettings() {
        let current = ensureSettings()
        emergencyContactName = current.emergencyContactName ?? ""
        emergencyContactPhone = current.emergencyContactPhone ?? ""
        doctorNote = current.doctorNote ?? ""
        isAppLockEnabled = current.isAppLockEnabled == true
    }

    private func saveSettings() {
        let current = ensureSettings()
        current.emergencyContactName = emergencyContactName.trimmedOrNil
        current.emergencyContactPhone = emergencyContactPhone.trimmedOrNil
        current.doctorNote = doctorNote.trimmedOrNil
        current.isAppLockEnabled = isAppLockEnabled
        current.updatedAt = Date()
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("保存设置失败: \(error.localizedDescription)")
        }
    }

    private func updateAppLock(_ enabled: Bool) {
        if enabled && !AppLockManager.canUseDeviceAuthentication() {
            isAppLockEnabled = false
            showingAppLockUnavailable = true
            return
        }

        isAppLockEnabled = enabled
        saveSettings()
    }

    private func clearAllData() {
        checkIns.forEach(modelContext.delete)
        episodes.forEach(modelContext.delete)
        medications.forEach(modelContext.delete)
        frictions.forEach(modelContext.delete)
        sleepSessions.forEach(modelContext.delete)

        let current = ensureSettings()
        current.emergencyContactName = nil
        current.emergencyContactPhone = nil
        current.doctorNote = nil
        current.hasAcceptedDisclaimer = true
        current.updatedAt = Date()

        emergencyContactName = ""
        emergencyContactPhone = ""
        doctorNote = ""

        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("清空数据失败: \(error.localizedDescription)")
        }
    }

    @discardableResult
    private func ensureSettings() -> AppSettings {
        if let current = settings.first {
            return current
        }
        let created = AppSettings(hasAcceptedDisclaimer: true)
        modelContext.insert(created)
        do {
            try modelContext.saveWithFeedback()
        } catch {
            print("创建设置失败: \(error.localizedDescription)")
        }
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
    .modelContainer(for: [DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self, MedicationItem.self, DoseChange.self, StudyFrictionLog.self, SleepSession.self, AppSettings.self], inMemory: true)
}
