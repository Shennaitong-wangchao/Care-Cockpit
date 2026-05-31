import XCTest
@testable import CareCockpit

// SmartDefaultsService 单测（A6 / 契约 WS-4.5 / R11）。
// 纯函数：注入固定 calendar + 时间 + 历史，断言预填值确定可复现。
final class SmartDefaultsServiceTests: XCTestCase {

    private var calendar = Calendar(identifier: .gregorian)

    // 造一个指定小时的 Date（用固定参考日，避免依赖当天）。
    private func date(hour: Int) -> Date {
        var comps = DateComponents()
        comps.year = 2026; comps.month = 5; comps.day = 31
        comps.hour = hour; comps.minute = 0
        return calendar.date(from: comps)!
    }

    // MARK: - timeOfDay 分段

    func testTimeOfDayBuckets() {
        XCTAssertEqual(SmartDefaultsService.timeOfDay(at: date(hour: 2), calendar: calendar), .earlyMorning)
        XCTAssertEqual(SmartDefaultsService.timeOfDay(at: date(hour: 8), calendar: calendar), .morning)
        XCTAssertEqual(SmartDefaultsService.timeOfDay(at: date(hour: 14), calendar: calendar), .afternoon)
        XCTAssertEqual(SmartDefaultsService.timeOfDay(at: date(hour: 20), calendar: calendar), .evening)
        XCTAssertEqual(SmartDefaultsService.timeOfDay(at: date(hour: 23), calendar: calendar), .night)
    }

    // MARK: - mostFrequent 众数

    func testMostFrequentPicksMode() {
        XCTAssertEqual(SmartDefaultsService.mostFrequent(["a", "b", "a", "c"]), "a")
    }

    func testMostFrequentEmptyReturnsNil() {
        XCTAssertNil(SmartDefaultsService.mostFrequent([] as [String]))
    }

    func testMostFrequentTieBreaksToMoreRecent() {
        // 数组按时间降序传入（首个最近）。a 与 b 各 1 次，应取更近的 a。
        XCTAssertEqual(SmartDefaultsService.mostFrequent(["a", "b"]), "a")
    }

    func testMostFrequentOnlyLooksAtWindow() {
        // 窗口 5：前 5 个全是 x，超窗口的 y 不计入。
        let values = Array(repeating: "x", count: 5) + Array(repeating: "y", count: 10)
        XCTAssertEqual(SmartDefaultsService.mostFrequent(values), "x")
    }

    // MARK: - 用药默认值

    func testMedicationDefaultsUsesLastInputForNameAndDose() {
        let recent = [
            MedicationLog(medicineName: "舍曲林", doseText: "1片", reason: "医生安排"),
            MedicationLog(medicineName: "劳拉", doseText: "0.5片", reason: "焦虑发作")
        ]
        let d = SmartDefaultsService.medicationDefaults(recentLogs: recent, now: date(hour: 14), calendar: calendar)
        XCTAssertEqual(d.medicineName, "舍曲林") // 取最近一次
        XCTAssertEqual(d.doseText, "1片")
        XCTAssertEqual(d.reason, "医生安排") // 下午时段取上次原因
    }

    func testMedicationDefaultsReasonIsBedtimeInEvening() {
        let recent = [MedicationLog(medicineName: "舍曲林", doseText: "1片", reason: "焦虑发作")]
        let d = SmartDefaultsService.medicationDefaults(recentLogs: recent, now: date(hour: 22), calendar: calendar)
        XCTAssertEqual(d.reason, "睡前") // 深夜时段默认睡前
    }

    func testMedicationDefaultsEmptyHistoryFallsBack() {
        let d = SmartDefaultsService.medicationDefaults(recentLogs: [], now: date(hour: 14), calendar: calendar)
        XCTAssertEqual(d.medicineName, "")
        XCTAssertEqual(d.doseText, "按医嘱")
        XCTAssertEqual(d.reason, "医生安排")
    }

    // MARK: - 睡眠类型默认值

    func testSleepTypeDefaultDaytimeIsNap() {
        XCTAssertEqual(SmartDefaultsService.sleepTypeDefault(now: date(hour: 14), calendar: calendar), "午睡")
    }

    func testSleepTypeDefaultNightIsNightSleep() {
        XCTAssertEqual(SmartDefaultsService.sleepTypeDefault(now: date(hour: 23), calendar: calendar), "夜间睡眠")
        XCTAssertEqual(SmartDefaultsService.sleepTypeDefault(now: date(hour: 2), calendar: calendar), "夜间睡眠")
    }

    // MARK: - 每日状态默认值

    func testCheckInDefaultsAveragesRecent() {
        let recent = [
            DailyCheckIn(moodScore: 6, anxietyScore: 4, energyScore: 6, sleepHours: 7, sleepQuality: 6, startupDifficulty: 4),
            DailyCheckIn(moodScore: 4, anxietyScore: 6, energyScore: 4, sleepHours: 8, sleepQuality: 4, startupDifficulty: 6)
        ]
        let d = SmartDefaultsService.checkInDefaults(recentCheckIns: recent)
        XCTAssertEqual(d.moodScore, 5)
        XCTAssertEqual(d.anxietyScore, 5)
        XCTAssertEqual(d.energyScore, 5)
        XCTAssertEqual(d.sleepHours, 7.5, accuracy: 0.001)
        XCTAssertEqual(d.sleepQuality, 5)
        XCTAssertEqual(d.startupDifficulty, 5)
    }

    func testCheckInDefaultsEmptyHistoryIsNeutral() {
        let d = SmartDefaultsService.checkInDefaults(recentCheckIns: [])
        XCTAssertEqual(d, SmartDefaultsService.CheckInDefaults(moodScore: 5, anxietyScore: 5, energyScore: 5, sleepHours: 7, sleepQuality: 5, startupDifficulty: 5))
    }

    func testCheckInDefaultsOnlyAveragesWindow() {
        // 窗口外的极端值不应拉偏均值：前 5 条均为 5，后面 10 条均为 0。
        let window = Array(repeating: DailyCheckIn(moodScore: 5, anxietyScore: 5, energyScore: 5, sleepHours: 7, sleepQuality: 5, startupDifficulty: 5), count: 5)
        let old = Array(repeating: DailyCheckIn(moodScore: 0, anxietyScore: 0, energyScore: 0, sleepHours: 0, sleepQuality: 0, startupDifficulty: 0), count: 10)
        let d = SmartDefaultsService.checkInDefaults(recentCheckIns: window + old)
        XCTAssertEqual(d.moodScore, 5)
        XCTAssertEqual(d.sleepHours, 7, accuracy: 0.001)
    }

    // MARK: - 启动困难最小下一步默认值

    func testMinimumNextStepDefaultUsesMostFrequent() {
        let recent = [
            StudyFrictionLog(minimumNextStep: "只写标题"),
            StudyFrictionLog(minimumNextStep: "只写标题"),
            StudyFrictionLog(minimumNextStep: "只打开书")
        ]
        XCTAssertEqual(SmartDefaultsService.minimumNextStepDefault(recentLogs: recent), "只写标题")
    }

    func testMinimumNextStepDefaultEmptyFallsBack() {
        XCTAssertEqual(SmartDefaultsService.minimumNextStepDefault(recentLogs: []), "只打开书")
    }
}
