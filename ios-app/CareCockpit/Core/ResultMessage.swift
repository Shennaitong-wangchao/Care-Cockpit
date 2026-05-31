import Foundation

struct ResultMessage: Equatable, Identifiable {
    enum Kind: Equatable {
        case success
        case notice
        case error
    }

    let id = UUID()
    var text: String
    var kind: Kind
}
