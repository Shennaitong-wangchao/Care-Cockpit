import SwiftData
import SwiftUI

@main
struct CareCockpitApp: App {
    private let sharedModelContainer: ModelContainer = ModelContainerFactory.makeContainer()
    // 全局深链路由：Widget 深链 / App Intents 都汇聚到这里（WS-4.3 / WS-4.4）。
    @State private var router = AppRouter.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(router)
                // Widget 点击投递的 carecockpit://open/... 深链由此进入；无法识别则忽略，不崩（R12）。
                .onOpenURL { url in
                    router.handle(url: url)
                }
        }
        .modelContainer(sharedModelContainer)
    }
}
