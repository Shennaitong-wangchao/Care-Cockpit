import XCTest
@testable import CareCockpit

final class SafetyPlanTests: XCTestCase {
    func testSafetyPlanDTOEncodeDecode() throws {
        let plan = SafetyPlanDTO(emergencyContactName: "妈妈", emergencyContactPhone: "123", helpfulCalmingActions: "陪我坐一会")

        let data = try JSONEncoder().encode(plan)
        let decoded = try JSONDecoder().decode(SafetyPlanDTO.self, from: data)

        XCTAssertEqual(decoded.emergencyContactName, "妈妈")
        XCTAssertEqual(decoded.emergencyContactPhone, "123")
        XCTAssertEqual(decoded.helpfulCalmingActions, "陪我坐一会")
    }

    func testSafetyPlanExportIncludesEmergencyContact() {
        let text = SafetyPlanDTO(emergencyContactName: "妈妈", emergencyContactPhone: "123").exportText()

        XCTAssertTrue(text.contains("妈妈"))
        XCTAssertTrue(text.contains("123"))
        XCTAssertTrue(text.contains("紧急情况下请联系家人、医生或急救"))
    }

    func testSafetyPlanRedactionHidesPhone() {
        let text = SafetyPlanDTO(emergencyContactName: "妈妈", emergencyContactPhone: "123")
            .exportText(redactionOptions: ExportRedactionOptions(hidesEmergencyPhone: true))

        XCTAssertTrue(text.contains("妈妈"))
        XCTAssertFalse(text.contains("123"))
        XCTAssertTrue(text.contains("已隐藏"))
    }

    func testSafetyPlanDoesNotContainDangerousAdvice() {
        let text = SafetyPlanDTO().exportText()

        XCTAssertFalse(text.contains("自伤方法"))
        XCTAssertFalse(text.contains("危险行为"))
        XCTAssertEqual(SafetyTextPolicy.forbiddenMatches(in: text), [])
    }
}
