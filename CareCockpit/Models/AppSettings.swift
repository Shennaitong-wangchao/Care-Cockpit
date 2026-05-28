import Foundation
import SwiftData

@Model
final class AppSettings {
    @Attribute(.unique) var id: UUID
    var emergencyContactName: String?
    var emergencyContactPhone: String?
    var doctorNote: String?
    var hasAcceptedDisclaimer: Bool
    var isAppLockEnabled: Bool?
    var createdAt: Date
    var updatedAt: Date

    init(
        id: UUID = UUID(),
        emergencyContactName: String? = nil,
        emergencyContactPhone: String? = nil,
        doctorNote: String? = nil,
        hasAcceptedDisclaimer: Bool = false,
        isAppLockEnabled: Bool? = false,
        createdAt: Date = Date(),
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.emergencyContactName = emergencyContactName
        self.emergencyContactPhone = emergencyContactPhone
        self.doctorNote = doctorNote
        self.hasAcceptedDisclaimer = hasAcceptedDisclaimer
        self.isAppLockEnabled = isAppLockEnabled
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
