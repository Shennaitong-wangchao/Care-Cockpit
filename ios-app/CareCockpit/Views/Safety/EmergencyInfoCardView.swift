import SwiftData
import SwiftUI

// 离线急救信息卡编辑界面（服务 D6）：病史 / 过敏 / 当前用药 / 紧急联系人，完全本地。
// 单例式：只维护一张卡，没有则在保存时创建。这是用户自填的应急信息，不是医疗建议（R5/R7）。
struct EmergencyInfoCardView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.dismiss) private var dismiss
    @Query private var cards: [EmergencyInfoCard]

    @State private var medicalHistory = ""
    @State private var allergies = ""
    @State private var currentMedications = ""
    @State private var emergencyContactName = ""
    @State private var emergencyContactPhone = ""
    @State private var loaded = false

    private var existingCard: EmergencyInfoCard? { cards.first }

    var body: some View {
        Form {
            Section {
                Text("这是你自己填的离线急救信息，只存在本机、断网也能看，不是医疗诊断或治疗建议。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("病史与过敏") {
                TextField("重要病史（如癫痫、心脏病史）", text: $medicalHistory, axis: .vertical)
                    .lineLimit(2...6)
                TextField("过敏（药物 / 食物等）", text: $allergies, axis: .vertical)
                    .lineLimit(2...6)
            }

            Section("当前用药") {
                TextField("正在吃的药和剂量", text: $currentMedications, axis: .vertical)
                    .lineLimit(2...6)
            }

            Section("紧急联系人") {
                TextField("姓名", text: $emergencyContactName)
                TextField("电话", text: $emergencyContactPhone)
                    .keyboardType(.phonePad)
            }
        }
        .navigationTitle("离线急救信息卡")
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") {
                    save()
                    dismiss()
                }
            }
        }
        .onAppear(perform: loadIfNeeded)
        .onDisappear(perform: save)
    }

    // 首次出现时把已存在的卡片读进编辑状态；用 loaded 防止覆盖用户输入。
    private func loadIfNeeded() {
        guard !loaded else { return }
        if let card = existingCard {
            medicalHistory = card.medicalHistory
            allergies = card.allergies
            currentMedications = card.currentMedications
            emergencyContactName = card.emergencyContactName
            emergencyContactPhone = card.emergencyContactPhone
        }
        loaded = true
    }

    // upsert：有卡更新、无卡新建。全空时不创建空卡（避免脏数据）。
    private func save() {
        let trimmedFields = [medicalHistory, allergies, currentMedications, emergencyContactName, emergencyContactPhone]
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
        let allEmpty = trimmedFields.allSatisfy { $0.isEmpty }

        if let card = existingCard {
            card.medicalHistory = medicalHistory
            card.allergies = allergies
            card.currentMedications = currentMedications
            card.emergencyContactName = emergencyContactName
            card.emergencyContactPhone = emergencyContactPhone
            card.updatedAt = Date()
        } else if !allEmpty {
            let card = EmergencyInfoCard(
                medicalHistory: medicalHistory,
                allergies: allergies,
                currentMedications: currentMedications,
                emergencyContactName: emergencyContactName,
                emergencyContactPhone: emergencyContactPhone
            )
            modelContext.insert(card)
        }
    }
}

#Preview {
    NavigationStack {
        EmergencyInfoCardView()
    }
    .modelContainer(for: [EmergencyInfoCard.self], inMemory: true)
}
