import XCTest
@testable import CareCockpit

// NoopHealthDataProvider 与健康适配器类型的降级行为单测（守 R12 / WS-0.3）。
final class NoopHealthDataProviderTests: XCTestCase {

    private let provider = NoopHealthDataProvider()

    // 降级实现：能力恒不可用。
    func testIsAvailableReturnsFalse() {
        XCTAssertFalse(provider.isAvailable())
    }

    // 降级实现：授权状态恒为 unavailable（未授权）。
    func testAuthorizationStatusIsUnavailable() async {
        let status = await provider.authorizationStatus()
        XCTAssertEqual(status, .unavailable)
    }

    // 降级实现：请求授权恒失败。
    func testRequestAuthorizationReturnsFalse() async {
        let granted = await provider.requestAuthorization()
        XCTAssertFalse(granted)
    }

    // 降级实现：读睡眠返回空数组且不抛错，让上层回退纯手录。
    func testReadSleepSessionsReturnsEmptyWithoutThrowing() async throws {
        let samples = try await provider.readSleepSessions(since: Date(timeIntervalSince1970: 0))
        XCTAssertTrue(samples.isEmpty)
    }

    // HealthAuthStatus 四态齐全且互不相等，防止后续误改枚举语义。
    func testHealthAuthStatusCasesAreDistinct() {
        let all: [HealthAuthStatus] = [.notDetermined, .authorized, .denied, .unavailable]
        XCTAssertEqual(Set(all.map(String.init(describing:))).count, 4)
    }

    // ImportedSleepSample 的 sourceApp 默认值为 nil，便于 Wave 1 映射时按需填充。
    func testImportedSleepSampleDefaultsSourceAppToNil() {
        let start = Date(timeIntervalSince1970: 1_000)
        let end = Date(timeIntervalSince1970: 2_000)
        let sample = ImportedSleepSample(externalId: "abc", start: start, end: end)
        XCTAssertNil(sample.sourceApp)
        XCTAssertEqual(sample.externalId, "abc")
        XCTAssertEqual(sample.start, start)
        XCTAssertEqual(sample.end, end)
    }
}
