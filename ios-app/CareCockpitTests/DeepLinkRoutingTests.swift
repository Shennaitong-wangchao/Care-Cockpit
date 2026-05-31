import XCTest
@testable import CareCockpit

// WS-4.3 / WS-4.4：深链与路由单测（R11）。
// 覆盖：URL 编解码往返、非法 URL 降级（R12）、App Intents → 路由投递、UI 消费后清空。
final class DeepLinkRoutingTests: XCTestCase {

    // MARK: - DeepLink URL 往返

    func testEveryDeepLinkRoundTripsThroughURL() {
        // 每个深链编码成 URL 再解析回来，必须逐一相等，保证 Widget 投递与 App 解析口径一致（R9）。
        for link in DeepLink.allCases {
            let parsed = DeepLink(url: link.url)
            XCTAssertEqual(parsed, link, "深链 \(link.rawValue) URL 往返不一致")
        }
    }

    func testDeepLinkURLUsesExpectedSchemeAndHost() {
        let url = DeepLink.crisis.url
        XCTAssertEqual(url.scheme, "carecockpit")
        XCTAssertEqual(url.host, "open")
        XCTAssertEqual(url.path, "/crisis")
    }

    // MARK: - 非法 / 陌生 URL 降级（R12，不崩、返回 nil）

    func testUnknownURLReturnsNil() {
        XCTAssertNil(DeepLink(url: URL(string: "carecockpit://open/unknown")!))
        XCTAssertNil(DeepLink(url: URL(string: "https://example.com/episode")!))
        XCTAssertNil(DeepLink(url: URL(string: "carecockpit://wronghost/episode")!))
        XCTAssertNil(DeepLink(url: URL(string: "carecockpit://open/")!))
    }

    // MARK: - AppRouter 投递与消费

    @MainActor
    func testRouteSetsPendingLink() {
        let router = AppRouter()
        XCTAssertNil(router.pendingLink)
        router.route(to: .newMedicationLog)
        XCTAssertEqual(router.pendingLink, .newMedicationLog)
    }

    @MainActor
    func testHandleURLSetsPendingLink() {
        let router = AppRouter()
        router.handle(url: DeepLink.newAnxietyEpisode.url)
        XCTAssertEqual(router.pendingLink, .newAnxietyEpisode)
    }

    @MainActor
    func testHandleUnknownURLLeavesPendingNil() {
        // 陌生深链不应改写状态（R12 降级：静默忽略）。
        let router = AppRouter()
        router.handle(url: URL(string: "carecockpit://open/bogus")!)
        XCTAssertNil(router.pendingLink)
    }

    @MainActor
    func testConsumeClearsPendingLink() {
        let router = AppRouter()
        router.route(to: .crisis)
        XCTAssertEqual(router.pendingLink, .crisis)
        router.consume()
        XCTAssertNil(router.pendingLink)
    }
}
