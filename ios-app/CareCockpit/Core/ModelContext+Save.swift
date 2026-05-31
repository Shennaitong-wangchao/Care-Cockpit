import SwiftData
import Foundation

extension ModelContext {
    /// Saves the context and throws on failure so callers must handle failure explicitly.
    /// Replaces the dangerous `try? modelContext.save()` pattern.
    func saveWithFeedback() throws {
        try save()
    }
}
