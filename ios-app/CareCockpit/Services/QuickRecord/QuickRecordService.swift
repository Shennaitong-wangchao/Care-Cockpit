import Foundation
import SwiftData

// MARK: - QuickRecordService（A7 事后补录与时间回溯 / 契约 WS-4.5）
// 难受时「只点一下」就落一笔最小合法记录，事后用现有表单二次编辑补细节（复用 existing 更新逻辑）。
// 设计：
//   ① 工厂函数纯构造最小记录对象（无 IO），保证只填必填项即合法——可单测「最小记录合法性」。
//   ② save 系列把对象 insert 进 context 并保存，失败抛出交调用方处理（不静默吞错）。
//   ③ 最小记录的内容刻意保守、可识别（如「按医嘱药物」），方便用户事后认出并补全。
// 合法性以各 Validator 为准：本服务的工厂值必须让对应 Validator 返回无 error。

enum QuickRecordService {

    // MARK: - 最小记录工厂（纯构造，不落库）

    // 焦虑发作最小记录：仅记录此刻时间与中性强度，症状/触发/缓解全空，事后补。
    static func makeMinimalAnxietyEpisode(now: Date = Date()) -> AnxietyEpisode {
        AnxietyEpisode(startTime: now, intensity: 5, createdAt: now, updatedAt: now)
    }

    // 用药最小记录：药名/剂量用可识别占位，满足「非空」必填，事后改成真实药名剂量。
    static func makeMinimalMedicationLog(now: Date = Date()) -> MedicationLog {
        MedicationLog(
            time: now,
            medicineName: "按医嘱药物",
            doseText: "按医嘱",
            reason: "医生安排",
            createdAt: now,
            updatedAt: now
        )
    }

    // 每日状态最小记录：全用中性默认分数，直接合法。
    static func makeMinimalDailyCheckIn(now: Date = Date()) -> DailyCheckIn {
        DailyCheckIn(date: now, createdAt: now, updatedAt: now)
    }

    // 睡眠最小记录：仅记开始时间，不填结束/时长（无时长即不触发时长校验），事后补。
    static func makeMinimalSleepSession(now: Date = Date()) -> SleepSession {
        SleepSession(startTime: now, endTime: nil, durationMinutes: nil, createdAt: now, updatedAt: now)
    }

    // 启动困难最小记录：计划与最小动作用占位/默认值，满足必填，事后补。
    static func makeMinimalStudyFrictionLog(now: Date = Date()) -> StudyFrictionLog {
        StudyFrictionLog(
            time: now,
            plannedTask: "未填写",
            minimumNextStep: "只打开书",
            createdAt: now,
            updatedAt: now
        )
    }

    // MARK: - 合法性自检（纯函数，供单测断言最小记录都过各自 Validator）

    // 返回某条最小记录在对应 Validator 下是否「无 error」（warning 允许，不阻断保存）。
    static func minimalRecordsAreValid() -> Bool {
        let anxiety = AnxietyEpisodeValidator.validate(
            startTime: makeMinimalAnxietyEpisode().startTime,
            endTime: nil,
            intensity: makeMinimalAnxietyEpisode().intensity,
            symptoms: [], triggers: [], copingActions: []
        )
        let med = MedicationLogValidator.validate(
            medicineName: makeMinimalMedicationLog().medicineName,
            doseText: makeMinimalMedicationLog().doseText,
            sedationLevel: makeMinimalMedicationLog().sedationLevel,
            sedationDurationHoursText: ""
        )
        let checkIn = DailyCheckInValidator.validate(
            moodScore: 5, anxietyScore: 5, energyScore: 5,
            sleepHours: 7, sleepQuality: 5, startupDifficulty: 5, note: ""
        )
        let sleep = SleepSessionValidator.validate(
            startTime: makeMinimalSleepSession().startTime,
            endTime: nil, durationMinutes: nil,
            sleepQuality: 5, wakeEnergy: 5, wakeMood: 5, note: ""
        )
        let study = StudyFrictionValidator.validate(
            plannedTask: makeMinimalStudyFrictionLog().plannedTask,
            minimumNextStep: makeMinimalStudyFrictionLog().minimumNextStep
        )
        return ![anxiety, med, checkIn, sleep, study].contains { $0.hasErrors }
    }

    // MARK: - 一键落库（insert + save，失败抛出交调用方处理）

    @discardableResult
    static func quickSaveAnxietyEpisode(into context: ModelContext, now: Date = Date()) throws -> AnxietyEpisode {
        let record = makeMinimalAnxietyEpisode(now: now)
        context.insert(record)
        try context.saveWithFeedback()
        return record
    }

    @discardableResult
    static func quickSaveMedicationLog(into context: ModelContext, now: Date = Date()) throws -> MedicationLog {
        let record = makeMinimalMedicationLog(now: now)
        context.insert(record)
        try context.saveWithFeedback()
        return record
    }

    @discardableResult
    static func quickSaveDailyCheckIn(into context: ModelContext, now: Date = Date()) throws -> DailyCheckIn {
        let record = makeMinimalDailyCheckIn(now: now)
        context.insert(record)
        try context.saveWithFeedback()
        return record
    }
}
