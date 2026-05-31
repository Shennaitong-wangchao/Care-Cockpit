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

    // 紧邻在违规词前的否定词予以豁免，避免「不建议服药」「无需加药」这类否定表达被误判。
    private static let negationPrefixes = ["不", "无需", "不要", "未", "别", "勿", "无须"]

    static func forbiddenMatches(in text: String) -> [String] {
        forbiddenPhrases.filter { phrase in
            occurrences(of: phrase, in: text).contains { !isNegated(at: $0, in: text) }
        }
    }

    static func isAllowed(_ text: String) -> Bool {
        forbiddenMatches(in: text).isEmpty
    }

    private static func occurrences(of phrase: String, in text: String) -> [String.Index] {
        var indices: [String.Index] = []
        var searchStart = text.startIndex
        while let range = text.range(of: phrase, range: searchStart..<text.endIndex) {
            indices.append(range.lowerBound)
            searchStart = range.upperBound
        }
        return indices
    }

    private static func isNegated(at matchStart: String.Index, in text: String) -> Bool {
        let prefix = text[text.startIndex..<matchStart]
        return negationPrefixes.contains { prefix.hasSuffix($0) }
    }
}
