import XCTest
@testable import CareCockpit

// 语音意图解析单测（A3 / 契约 WS-4.2，R11）。纯逻辑、无平台依赖，断言确定。
final class VoiceIntentParserTests: XCTestCase {

    // MARK: 类型识别

    func testParsesAnxietyByKeywords() {
        let draft = VoiceIntentParser.parse("刚才突然心慌手抖，感觉要惊恐发作了")
        XCTAssertEqual(draft.recordType, .anxiety)
        XCTAssertGreaterThan(draft.confidence, 0.5)
    }

    func testParsesMedicationByKeywords() {
        let draft = VoiceIntentParser.parse("刚吃了两片药")
        XCTAssertEqual(draft.recordType, .medication)
    }

    func testParsesSleepByKeywords() {
        let draft = VoiceIntentParser.parse("昨晚十一点睡的，睡了大概八小时")
        XCTAssertEqual(draft.recordType, .sleep)
    }

    func testParsesStudyFrictionByKeywords() {
        let draft = VoiceIntentParser.parse("又卡住了，作业一直开不了头一直拖延")
        XCTAssertEqual(draft.recordType, .studyFriction)
    }

    func testParsesDailyCheckInByKeywords() {
        let draft = VoiceIntentParser.parse("记一下今天的状态，心情还行精力一般")
        XCTAssertEqual(draft.recordType, .dailyCheckIn)
    }

    // MARK: 兜底与置信度

    func testUnknownWhenNoKeywordsMatch() {
        let draft = VoiceIntentParser.parse("随便念一段毫不相关的话")
        XCTAssertEqual(draft.recordType, .unknown)
        XCTAssertEqual(draft.confidence, 0)
        // 兜底也要把原文塞进 note 供用户校对。
        XCTAssertEqual(draft.prefill.note, "随便念一段毫不相关的话")
    }

    func testEmptyTranscriptIsUnknown() {
        let draft = VoiceIntentParser.parse("   ")
        XCTAssertEqual(draft.recordType, .unknown)
        XCTAssertTrue(draft.isLowConfidence)
    }

    func testTranscriptAlwaysGoesIntoNote() {
        let draft = VoiceIntentParser.parse("心慌发作")
        XCTAssertEqual(draft.prefill.note, "心慌发作")
    }

    func testDraftStartsUnconfirmed() {
        let draft = VoiceIntentParser.parse("心慌发作")
        XCTAssertFalse(draft.isConfirmed, "解析只产出草稿，绝不自动确认")
    }

    // MARK: 字段预填

    func testExtractScoreInRange() {
        XCTAssertEqual(VoiceIntentParser.extractScore(from: "焦虑强度大概7分"), 7)
        XCTAssertEqual(VoiceIntentParser.extractScore(from: "强度0"), 0)
        XCTAssertEqual(VoiceIntentParser.extractScore(from: "打10分"), 10)
    }

    func testExtractScoreIgnoresOutOfRange() {
        // 11 超出 0...10，不应被当成强度。
        XCTAssertNil(VoiceIntentParser.extractScore(from: "强度11"))
        XCTAssertNil(VoiceIntentParser.extractScore(from: "完全没数字"))
    }

    func testAnxietyPrefillsSymptomsAndIntensity() {
        let draft = VoiceIntentParser.parse("惊恐发作，心慌胸闷，强度8")
        XCTAssertEqual(draft.recordType, .anxiety)
        XCTAssertEqual(draft.prefill.intensity, 8)
        XCTAssertEqual(draft.prefill.symptoms, ["心慌", "胸闷"])
    }

    func testExtractSymptomsIsDeterministicAndOrdered() {
        // 输入顺序打乱，输出按词表顺序，保证确定性。
        let a = VoiceIntentParser.extractSymptoms(from: "胸闷然后心慌")
        let b = VoiceIntentParser.extractSymptoms(from: "心慌然后胸闷")
        XCTAssertEqual(a, b)
        XCTAssertEqual(a, ["心慌", "胸闷"])
    }

    func testExtractMedicineName() {
        XCTAssertEqual(VoiceIntentParser.extractMedicineName(from: "吃了劳拉西泮，一片"), "劳拉西泮")
        XCTAssertEqual(VoiceIntentParser.extractMedicineName(from: "服用了舍曲林50毫克"), "舍曲林")
        XCTAssertNil(VoiceIntentParser.extractMedicineName(from: "今天状态描述没有触发词"))
    }
}
