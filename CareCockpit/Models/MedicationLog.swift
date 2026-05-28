import Foundation
import SwiftData

@Model
final class MedicationLog {
    @Attribute(.unique) var id: UUID
    var time: Date
    var medicineName: String
    var doseText: String
    var reason: String
    var effectOnsetMinutes: Int?
    var sedationLevel: Int
    var sedationDurationHours: Double?
    private var sideEffectsJSON: String
    var note: String
    var createdAt: Date
    var updatedAt: Date?

    var sideEffects: [String] {
        get { StringArrayCoding.decode(sideEffectsJSON) }
        set { sideEffectsJSON = StringArrayCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        time: Date = Date(),
        medicineName: String = "",
        doseText: String = "按医嘱",
        reason: String = "医生安排",
        effectOnsetMinutes: Int? = nil,
        sedationLevel: Int = 0,
        sedationDurationHours: Double? = nil,
        sideEffects: [String] = [],
        note: String = "",
        createdAt: Date = Date(),
        updatedAt: Date? = Date()
    ) {
        self.id = id
        self.time = time
        self.medicineName = medicineName
        self.doseText = doseText
        self.reason = reason
        self.effectOnsetMinutes = effectOnsetMinutes
        self.sedationLevel = sedationLevel
        self.sedationDurationHours = sedationDurationHours
        self.sideEffectsJSON = StringArrayCoding.encode(sideEffects)
        self.note = note
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
