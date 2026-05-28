import Foundation

struct SafetyPlanDTO: Codable, Equatable {
    var emergencyContactName: String
    var emergencyContactPhone: String
    var doctorOrHospitalNote: String
    var neededHelpDuringAnxiety: String
    var helpfulCalmingActions: String
    var unwantedActions: String
    var urgentContactSignals: String
    var groundingSteps: String
    var safetySentence: String
    var updatedAt: Date

    init(
        emergencyContactName: String = "",
        emergencyContactPhone: String = "",
        doctorOrHospitalNote: String = "",
        neededHelpDuringAnxiety: String = "",
        helpfulCalmingActions: String = "",
        unwantedActions: String = "",
        urgentContactSignals: String = "",
        groundingSteps: String = "慢慢呼气；说出 5 个看到的东西；摸到一个稳定物体；联系可信任的人。",
        safetySentence: String = "这是一阵状态波动，我可以先求助，不需要独自硬撑。",
        updatedAt: Date = Date()
    ) {
        self.emergencyContactName = emergencyContactName
        self.emergencyContactPhone = emergencyContactPhone
        self.doctorOrHospitalNote = doctorOrHospitalNote
        self.neededHelpDuringAnxiety = neededHelpDuringAnxiety
        self.helpfulCalmingActions = helpfulCalmingActions
        self.unwantedActions = unwantedActions
        self.urgentContactSignals = urgentContactSignals
        self.groundingSteps = groundingSteps
        self.safetySentence = safetySentence
        self.updatedAt = updatedAt
    }

    var isEmpty: Bool {
        [
            emergencyContactName,
            emergencyContactPhone,
            doctorOrHospitalNote,
            neededHelpDuringAnxiety,
            helpfulCalmingActions,
            unwantedActions,
            urgentContactSignals,
            groundingSteps,
            safetySentence
        ].allSatisfy { $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    func exportText(redactionOptions: ExportRedactionOptions = .none) -> String {
        let phone = redactionOptions.hidesEmergencyPhone && !emergencyContactPhone.isEmpty ? "已隐藏" : emergencyContactPhone.emptyFallback
        let lines = [
            "# Care Cockpit 安全计划",
            "",
            "这是一张用户自定义的应急信息卡，不是医疗诊断或治疗建议。紧急情况下请联系家人、医生或急救。",
            "",
            "## 紧急联系人",
            "- 姓名：\(emergencyContactName.emptyFallback)",
            "- 电话：\(phone)",
            "",
            "## 医生/医院备注",
            doctorOrHospitalNote.emptyFallback,
            "",
            "## 我焦虑发作时通常需要什么帮助",
            neededHelpDuringAnxiety.emptyFallback,
            "",
            "## 对我有效的安抚方式",
            helpfulCalmingActions.emptyFallback,
            "",
            "## 我不希望别人怎么做",
            unwantedActions.emptyFallback,
            "",
            "## 出现哪些情况需要立刻联系家人/医生/急救",
            urgentContactSignals.emptyFallback,
            "",
            "## 常用呼吸 / grounding 步骤",
            groundingSteps.emptyFallback,
            "",
            "## 自定义安全句子",
            safetySentence.emptyFallback,
            "",
            AppConstants.urgentHelpNotice
        ]
        return lines.joined(separator: "\n")
    }
}

enum SafetyPlanStore {
    private static let key = "careCockpit.safetyPlan.v1"

    static func load(defaults: UserDefaults = .standard) -> SafetyPlanDTO {
        guard let data = defaults.data(forKey: key),
              let plan = try? JSONDecoder().decode(SafetyPlanDTO.self, from: data) else {
            return SafetyPlanDTO()
        }
        return plan
    }

    static func save(_ plan: SafetyPlanDTO, defaults: UserDefaults = .standard) {
        guard let data = try? JSONEncoder().encode(plan) else { return }
        defaults.set(data, forKey: key)
    }
}

private extension String {
    var emptyFallback: String {
        let trimmed = trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? "未填写" : trimmed
    }
}
