import Foundation
import SwiftData

@Model
final class AnxietyEpisode {
    @Attribute(.unique) var id: UUID
    var startTime: Date
    var endTime: Date?
    var intensity: Int
    private var symptomsJSON: String
    private var triggersJSON: String
    private var copingActionsJSON: String
    var medicationTaken: Bool
    var note: String
    var createdAt: Date
    var updatedAt: Date?

    var symptoms: [String] {
        get { StringArrayCoding.decode(symptomsJSON) }
        set { symptomsJSON = StringArrayCoding.encode(newValue) }
    }

    var triggers: [String] {
        get { StringArrayCoding.decode(triggersJSON) }
        set { triggersJSON = StringArrayCoding.encode(newValue) }
    }

    var copingActions: [String] {
        get { StringArrayCoding.decode(copingActionsJSON) }
        set { copingActionsJSON = StringArrayCoding.encode(newValue) }
    }

    init(
        id: UUID = UUID(),
        startTime: Date = Date(),
        endTime: Date? = nil,
        intensity: Int = 5,
        symptoms: [String] = [],
        triggers: [String] = [],
        copingActions: [String] = [],
        medicationTaken: Bool = false,
        note: String = "",
        createdAt: Date = Date(),
        updatedAt: Date? = Date()
    ) {
        self.id = id
        self.startTime = startTime
        self.endTime = endTime
        self.intensity = intensity
        self.symptomsJSON = StringArrayCoding.encode(symptoms)
        self.triggersJSON = StringArrayCoding.encode(triggers)
        self.copingActionsJSON = StringArrayCoding.encode(copingActions)
        self.medicationTaken = medicationTaken
        self.note = note
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}
