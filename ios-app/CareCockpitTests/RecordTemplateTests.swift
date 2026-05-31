import XCTest
@testable import CareCockpit

// RecordTemplate / RecordTemplateService 单测（A8 / 契约 WS-4.5 / R11）。
// 覆盖：负载 JSON 编解码往返与脏数据兜底、从记录抽取负载、一键带出到表单 ViewModel。
final class RecordTemplateTests: XCTestCase {

    // MARK: - 负载编解码

    func testPayloadEncodeDecodeRoundTrip() {
        let payload = RecordTemplatePayload(
            medicineName: "舍曲林", doseText: "1片", reason: "睡前",
            sideEffects: ["困倦"], note: "药后困", tags: ["考试周"]
        )
        let json = RecordTemplatePayloadCoding.encode(payload)
        let decoded = RecordTemplatePayloadCoding.decode(json)
        XCTAssertEqual(decoded, payload)
    }

    func testPayloadDecodeEmptyReturnsEmptyPayload() {
        XCTAssertEqual(RecordTemplatePayloadCoding.decode(""), RecordTemplatePayload())
    }

    func testPayloadDecodeGarbageFallsBackToEmpty() {
        XCTAssertEqual(RecordTemplatePayloadCoding.decode("{not json"), RecordTemplatePayload())
    }

    func testPayloadDecodeMissingFieldsAreNil() {
        // 只含部分字段的旧 JSON 仍能解码，缺字段为 nil（向后兼容）。
        let decoded = RecordTemplatePayloadCoding.decode("{\"medicineName\":\"劳拉\"}")
        XCTAssertEqual(decoded.medicineName, "劳拉")
        XCTAssertNil(decoded.intensity)
        XCTAssertNil(decoded.tags)
    }

    // MARK: - kind 解码兜底

    func testKindDecodeUnknownFallsBackToMedication() {
        XCTAssertEqual(RecordTemplateKind.decode("nope"), .medication)
        XCTAssertEqual(RecordTemplateKind.decode("anxietyEpisode"), .anxietyEpisode)
    }

    // MARK: - 模型属性往返

    func testTemplateModelExposesKindAndPayload() {
        let template = RecordTemplate(
            name: "睡前舍曲林", kind: .medication,
            payload: RecordTemplatePayload(medicineName: "舍曲林", doseText: "1片", reason: "睡前")
        )
        XCTAssertEqual(template.kind, .medication)
        XCTAssertEqual(template.payload.medicineName, "舍曲林")
        XCTAssertEqual(template.payload.reason, "睡前")
    }

    // MARK: - 从已有记录抽取负载

    func testPayloadFromMedicationLog() {
        let log = MedicationLog(medicineName: "舍曲林", doseText: "1片", reason: "睡前", sideEffects: ["困倦"], note: "n", tags: ["t"])
        let p = RecordTemplateService.payload(from: log)
        XCTAssertEqual(p.medicineName, "舍曲林")
        XCTAssertEqual(p.doseText, "1片")
        XCTAssertEqual(p.sideEffects, ["困倦"])
        XCTAssertEqual(p.note, "n")
        XCTAssertEqual(p.tags, ["t"])
    }

    func testPayloadFromMedicationLogDropsEmptyNoteAndTags() {
        let log = MedicationLog(medicineName: "舍曲林", doseText: "1片", note: "", tags: [])
        let p = RecordTemplateService.payload(from: log)
        XCTAssertNil(p.note)
        XCTAssertNil(p.tags)
    }

    func testPayloadFromAnxietyEpisode() {
        let e = AnxietyEpisode(intensity: 7, symptoms: ["心慌"], triggers: ["学习"], copingActions: ["呼吸练习"], tags: ["考试周"])
        let p = RecordTemplateService.payload(from: e)
        XCTAssertEqual(p.intensity, 7)
        XCTAssertEqual(p.symptoms, ["心慌"])
        XCTAssertEqual(p.triggers, ["学习"])
        XCTAssertEqual(p.copingActions, ["呼吸练习"])
        XCTAssertEqual(p.tags, ["考试周"])
    }

    // MARK: - 一键带出到表单 ViewModel

    func testApplyMedicationTemplateToFormViewModel() {
        let template = RecordTemplate(
            name: "睡前舍曲林", kind: .medication,
            payload: RecordTemplatePayload(medicineName: "舍曲林", doseText: "1片", reason: "睡前", sideEffects: ["困倦"], note: "药后困", tags: ["考试周"])
        )
        let vm = MedicationLogFormViewModel()
        RecordTemplateService.apply(template, to: vm)
        XCTAssertEqual(vm.medicineName, "舍曲林")
        XCTAssertEqual(vm.doseText, "1片")
        XCTAssertEqual(vm.reason, "睡前")
        XCTAssertEqual(vm.selectedSideEffects, ["困倦"])
        XCTAssertEqual(vm.note, "药后困")
        XCTAssertEqual(vm.selectedTags, ["考试周"])
    }

    func testApplyAnxietyTemplateToFormViewModel() {
        let template = RecordTemplate(
            name: "典型发作", kind: .anxietyEpisode,
            payload: RecordTemplatePayload(intensity: 7, symptoms: ["心慌", "胸闷"], triggers: ["学习"], copingActions: ["呼吸练习"], tags: ["考试周"])
        )
        let vm = AnxietyEpisodeFormViewModel()
        RecordTemplateService.apply(template, to: vm)
        XCTAssertEqual(vm.intensity, 7)
        XCTAssertEqual(vm.selectedSymptoms, ["心慌", "胸闷"])
        XCTAssertEqual(vm.selectedTriggers, ["学习"])
        XCTAssertEqual(vm.selectedCopingActions, ["呼吸练习"])
        XCTAssertEqual(vm.selectedTags, ["考试周"])
    }

    func testApplyDoesNotClearFieldsAbsentFromTemplate() {
        // 模板只给药名，未给 reason → 带出后 reason 保持表单原默认值，不被清空。
        let template = RecordTemplate(
            name: "只给药名", kind: .medication,
            payload: RecordTemplatePayload(medicineName: "劳拉")
        )
        let vm = MedicationLogFormViewModel()
        let originalReason = vm.reason
        RecordTemplateService.apply(template, to: vm)
        XCTAssertEqual(vm.medicineName, "劳拉")
        XCTAssertEqual(vm.reason, originalReason)
    }
}
