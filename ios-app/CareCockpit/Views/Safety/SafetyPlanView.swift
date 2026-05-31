import SwiftUI
import UIKit

struct SafetyPlanView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var plan = SafetyPlanStore.load()
    @State private var redactionOptions = ExportRedactionOptions(hidesEmergencyPhone: false)
    @State private var copied = false

    private var exportText: String {
        plan.exportText(redactionOptions: redactionOptions)
    }

    var body: some View {
        Form {
            Section {
                Text("这是你自己填的应急信息卡，不是医疗建议。紧急情况请联系家人、医生或急救。")
                    .font(.callout)
                    .foregroundStyle(.secondary)
            }

            Section("紧急联系人") {
                TextField("紧急联系人姓名", text: $plan.emergencyContactName)
                TextField("紧急联系人电话", text: $plan.emergencyContactPhone)
                    .keyboardType(.phonePad)
                TextField("医生/医院备注", text: $plan.doctorOrHospitalNote, axis: .vertical)
                    .lineLimit(2...5)
            }

            Section("焦虑发作时") {
                TextField("我通常需要什么帮助", text: $plan.neededHelpDuringAnxiety, axis: .vertical)
                    .lineLimit(2...6)
                TextField("对我有效的安抚方式", text: $plan.helpfulCalmingActions, axis: .vertical)
                    .lineLimit(2...6)
                TextField("我不希望别人怎么做", text: $plan.unwantedActions, axis: .vertical)
                    .lineLimit(2...6)
            }

            Section("需要及时求助的情况") {
                TextField("出现哪些情况需要立刻联系家人/医生/急救", text: $plan.urgentContactSignals, axis: .vertical)
                    .lineLimit(2...6)
                TextField("常用呼吸 / grounding 步骤", text: $plan.groundingSteps, axis: .vertical)
                    .lineLimit(2...6)
                TextField("自定义安全句子", text: $plan.safetySentence, axis: .vertical)
                    .lineLimit(2...4)
            }

            Section {
                Toggle("分享时隐藏紧急联系人电话", isOn: $redactionOptions.hidesEmergencyPhone)

                Button {
                    UIPasteboard.general.string = exportText
                    copied = true
                } label: {
                    Label(copied ? "已复制安全计划" : "复制安全计划文本", systemImage: copied ? "checkmark" : "doc.on.doc")
                }

                ShareLink(item: exportText) {
                    Label("分享安全计划文本", systemImage: "square.and.arrow.up")
                }
            } header: {
                Text("分享")
            } footer: {
                Text("分享之前，确认对方是可信的人。安全计划里可能有你的联系人和就医信息。")
            }
        }
        .navigationTitle("安全计划")
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("保存") {
                    save()
                    dismiss()
                }
            }
        }
        .onDisappear(perform: save)
    }

    private func save() {
        plan.updatedAt = Date()
        SafetyPlanStore.save(plan)
    }
}

#Preview {
    NavigationStack {
        SafetyPlanView()
    }
}
