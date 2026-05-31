import XCTest
@testable import CareCockpit

final class CrisisDialServiceTests: XCTestCase {

    // MARK: - 号码清洗

    func testSanitizedPhoneStripsSpacesAndDashes() {
        XCTAssertEqual(CrisisDialService.sanitizedPhone("138-1234 5678"), "13812345678")
    }

    func testSanitizedPhoneKeepsLeadingPlus() {
        XCTAssertEqual(CrisisDialService.sanitizedPhone("+86 138 1234 5678"), "+8613812345678")
    }

    func testSanitizedPhoneDropsNonLeadingPlus() {
        // 非开头的 + 不保留，避免 tel: URL 解析异常。
        XCTAssertEqual(CrisisDialService.sanitizedPhone("138+1234"), "1381234")
    }

    func testSanitizedPhoneNilForEmptyOrPunctuationOnly() {
        XCTAssertNil(CrisisDialService.sanitizedPhone(nil))
        XCTAssertNil(CrisisDialService.sanitizedPhone(""))
        XCTAssertNil(CrisisDialService.sanitizedPhone("   "))
        XCTAssertNil(CrisisDialService.sanitizedPhone("---"))
    }

    // MARK: - 拨号动作（R12 降级：号码缺失不崩，返回 missingNumber）

    func testCallActionMissingNumberWhenNilOrEmpty() {
        XCTAssertEqual(CrisisDialService.callAction(phone: nil), .missingNumber)
        XCTAssertEqual(CrisisDialService.callAction(phone: ""), .missingNumber)
        XCTAssertEqual(CrisisDialService.callAction(phone: "   "), .missingNumber)
    }

    func testCallActionBuildsTelURL() {
        guard case .open(let url) = CrisisDialService.callAction(phone: "138 1234 5678") else {
            return XCTFail("应返回可拨打的 URL")
        }
        XCTAssertEqual(url.absoluteString, "tel:13812345678")
    }

    // MARK: - 短信动作

    func testMessageActionMissingNumber() {
        XCTAssertEqual(CrisisDialService.messageAction(phone: nil), .missingNumber)
    }

    func testMessageActionBuildsSmsURLWithEncodedBody() {
        guard case .open(let url) = CrisisDialService.messageAction(phone: "13812345678", body: "你好 帮我") else {
            return XCTFail("应返回可发送的 URL")
        }
        XCTAssertTrue(url.absoluteString.hasPrefix("sms:13812345678&body="))
        // 中文与空格必须经过百分号编码，否则进不了短信草稿。
        XCTAssertFalse(url.absoluteString.contains(" "))
        XCTAssertTrue(url.absoluteString.contains("%"))
    }

    func testDefaultHelpMessageIsNeutralAndAllowed() {
        // 求助文案不得包含禁词（守 R5/R6/R7）。
        XCTAssertTrue(SafetyTextPolicy.isAllowed(CrisisDialService.defaultHelpMessage))
    }

    // MARK: - 急救号码

    func testEmergencyServiceActionUsesConstant() {
        guard case .open(let url) = CrisisDialService.emergencyServiceAction() else {
            return XCTFail("急救号码应始终可拨打")
        }
        XCTAssertEqual(url.absoluteString, "tel:\(AppConstants.emergencyServiceNumber)")
    }
}
