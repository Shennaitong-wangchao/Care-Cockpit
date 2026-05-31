import Foundation

struct ExportRedactionOptions: Codable, Equatable {
    var hidesMedicineName: Bool
    var hidesDose: Bool
    var hidesDetailedNotes: Bool
    var hidesEmergencyPhone: Bool
    var hidesExactTime: Bool

    init(
        hidesMedicineName: Bool = false,
        hidesDose: Bool = false,
        hidesDetailedNotes: Bool = false,
        hidesEmergencyPhone: Bool = false,
        hidesExactTime: Bool = false
    ) {
        self.hidesMedicineName = hidesMedicineName
        self.hidesDose = hidesDose
        self.hidesDetailedNotes = hidesDetailedNotes
        self.hidesEmergencyPhone = hidesEmergencyPhone
        self.hidesExactTime = hidesExactTime
    }

    static let none = ExportRedactionOptions()

    var isRedacted: Bool {
        hidesMedicineName || hidesDose || hidesDetailedNotes || hidesEmergencyPhone || hidesExactTime
    }
}
