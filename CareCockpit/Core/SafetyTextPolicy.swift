import Foundation

enum SafetyTextPolicy {
    static let forbiddenPhrases = [
        "应当加药",
        "应当减药",
        "应当停药",
        "建议服药",
        "诊断为",
        "病情加重",
        "病情好转",
        "你患有",
        "你应该自行调整"
    ]

    static func forbiddenMatches(in text: String) -> [String] {
        forbiddenPhrases.filter { text.contains($0) }
    }

    static func isAllowed(_ text: String) -> Bool {
        forbiddenMatches(in: text).isEmpty
    }
}
