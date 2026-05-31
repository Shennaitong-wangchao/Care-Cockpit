import SwiftData
import SwiftUI

@main
struct CareCockpitApp: App {
    private let sharedModelContainer: ModelContainer = ModelContainerFactory.makeContainer()

    var body: some Scene {
        WindowGroup {
            RootView()
        }
        .modelContainer(sharedModelContainer)
    }
}
