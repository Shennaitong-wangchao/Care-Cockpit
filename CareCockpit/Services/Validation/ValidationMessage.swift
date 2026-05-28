import Foundation

enum ValidationSeverity: Equatable {
    case warning
    case error
}

struct ValidationMessage: Equatable, Identifiable {
    let id = UUID()
    let severity: ValidationSeverity
    let text: String

    static func warning(_ text: String) -> ValidationMessage {
        ValidationMessage(severity: .warning, text: text)
    }

    static func error(_ text: String) -> ValidationMessage {
        ValidationMessage(severity: .error, text: text)
    }
}

extension Array where Element == ValidationMessage {
    var hasErrors: Bool {
        contains { $0.severity == .error }
    }
}

