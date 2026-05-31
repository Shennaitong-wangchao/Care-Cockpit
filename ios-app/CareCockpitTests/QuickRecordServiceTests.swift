import XCTest
@testable import CareCockpit

// QuickRecordService 单测（A7 / 契约 WS-4.5 / R11）。
// 重点：最小记录都过各自 Validator（无 error），且字段满足必填占位。
final class QuickRecordServiceTests: XCTestCase {

    private let now = Date(timeIntervalSince1970: 1_700_000_000)

    // MARK: - 最小记录合法性（核心断言）

    func testAllMinimalRecordsAreValid() {
        XCTAssertTrue(QuickRecordService.minimalRecordsAreValid())
    }

    func testMinimalMedicationPassesValidator() {
        let log = QuickRecordService.makeMinimalMedicationLog(now: now)
        let messages = MedicationLogValidator.validate(
            medicineName: log.medicineName,
            doseText: log.doseText,
            sedationLevel: log.sedationLevel,
            sedationDurationHoursText: ""
        )
        XCTAssertFalse(messages.hasErrors)
        XCTAssertFalse(log.medicineName.isEmpty)
        XCTAssertFalse(log.doseText.isEmpty)
    }

    func testMinimalAnxietyPassesValidatorErrors() {
        let e = QuickRecordService.makeMinimalAnxietyEpisode(now: now)
        let messages = AnxietyEpisodeValidator.validate(
            startTime: e.startTime, endTime: nil, intensity: e.intensity,
            symptoms: [], triggers: [], copingActions: []
        )
        // 全空会有一条 warning（可补充），但不能有 error。
        XCTAssertFalse(messages.hasErrors)
        XCTAssertEqual(e.intensity, 5)
    }

    func testMinimalSleepHasNoDurationAndPasses() {
        let s = QuickRecordService.makeMinimalSleepSession(now: now)
        XCTAssertNil(s.endTime)
        XCTAssertNil(s.durationMinutes) // 无时长 → 不触发时长校验
        let messages = SleepSessionValidator.validate(
            startTime: s.startTime, endTime: nil, durationMinutes: nil,
            sleepQuality: s.sleepQuality, wakeEnergy: s.wakeEnergy, wakeMood: s.wakeMood, note: s.note
        )
        XCTAssertFalse(messages.hasErrors)
    }

    func testMinimalStudyFrictionPasses() {
        let log = QuickRecordService.makeMinimalStudyFrictionLog(now: now)
        let messages = StudyFrictionValidator.validate(
            plannedTask: log.plannedTask, minimumNextStep: log.minimumNextStep
        )
        XCTAssertFalse(messages.hasErrors)
    }

    func testMinimalRecordsUseProvidedTime() {
        XCTAssertEqual(QuickRecordService.makeMinimalAnxietyEpisode(now: now).startTime, now)
        XCTAssertEqual(QuickRecordService.makeMinimalMedicationLog(now: now).time, now)
        XCTAssertEqual(QuickRecordService.makeMinimalSleepSession(now: now).startTime, now)
    }

    // MARK: - 最小记录可被现有表单 ViewModel 二次编辑（事后补录路径）

    func testMinimalMedicationCanBeEditedViaExistingFormViewModel() {
        let log = QuickRecordService.makeMinimalMedicationLog(now: now)
        // 用 existing 初始化表单（编辑路径），改个药名应能保存而无 error。
        let vm = MedicationLogFormViewModel(existingLog: log)
        XCTAssertFalse(vm.isNew)
        vm.medicineName = "舍曲林"
        let messages = MedicationLogValidator.validate(
            medicineName: vm.medicineName, doseText: vm.doseText,
            sedationLevel: vm.sedationLevel, sedationDurationHoursText: vm.sedationDurationHoursText
        )
        XCTAssertFalse(messages.hasErrors)
    }
}
