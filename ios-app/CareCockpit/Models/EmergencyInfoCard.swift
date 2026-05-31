import Foundation
import SwiftData

// 离线急救信息卡（服务 D6）：病史、过敏、当前用药、紧急联系人，完全本地、危机时离线可用。
// 这是用户自己填的应急信息，不是医疗诊断或治疗建议（守 R5/R7）。
// 通常只有一张（单例式），但用 @Model 存储以便进备份并随设备迁移。
@Model
final class EmergencyInfoCard {
    @Attribute(.unique) var id: UUID
    var medicalHistory: String
    var allergies: String
    var currentMedications: String
    var emergencyContactName: String
    var emergencyContactPhone: String
    var updatedAt: Date

    init(
        id: UUID = UUID(),
        medicalHistory: String = "",
        allergies: String = "",
        currentMedications: String = "",
        emergencyContactName: String = "",
        emergencyContactPhone: String = "",
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.medicalHistory = medicalHistory
        self.allergies = allergies
        self.currentMedications = currentMedications
        self.emergencyContactName = emergencyContactName
        self.emergencyContactPhone = emergencyContactPhone
        self.updatedAt = updatedAt
    }

    // 全部字段为空时视为「未填写」，UI 据此引导用户填写、不展示空卡。
    var isEmpty: Bool {
        [
            medicalHistory,
            allergies,
            currentMedications,
            emergencyContactName,
            emergencyContactPhone
        ].allSatisfy { $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }
}
