import Foundation
import SwiftData

@Model
final class StudyFrictionLog {
    @Attribute(.unique) var id: UUID
    var time: Date
    var subject: String?
    var plannedTask: String
    private var frictionTypesJSON: String
    var minimumNextStep: String
    var completedMinimumStep: Bool
    var note: String
    var createdAt: Date
    var updatedAt: Date?

    var frictionTypes: [String] {
        get { StringArrayCoding.decode(frictionTypesJSON) }
        set { frictionTypesJSON = StringArrayCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        time: Date = Date(),
        subject: String? = nil,
        plannedTask: String = "",
        frictionTypes: [String] = [],
        minimumNextStep: String = "只打开书",
        completedMinimumStep: Bool = false,
        note: String = "",
        createdAt: Date = Date(),
        updatedAt: Date? = Date()
    ) {
        self.id = id
        self.time = time
        self.subject = subject
        self.plannedTask = plannedTask
        self.frictionTypesJSON = StringArrayCoding.encode(frictionTypes)
        self.minimumNextStep = minimumNextStep
        self.completedMinimumStep = completedMinimumStep
        self.note = note
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
