import Foundation
import SwiftData

enum SampleDataService {
    static let marker = "[SampleData]"

    static func insertSampleData(modelContext: ModelContext, now: Date = Date(), calendar: Calendar = .current) {
        let day0 = calendar.startOfDay(for: now)
        let day1 = calendar.date(byAdding: .day, value: -1, to: day0) ?? day0
        let day2 = calendar.date(byAdding: .day, value: -2, to: day0) ?? day0

        modelContext.insert(DailyCheckIn(
            date: day2,
            moodScore: 5,
            anxietyScore: 6,
            energyScore: 4,
            sleepHours: 6.5,
            sleepQuality: 5,
            bodyStatus: "药后困倦",
            startupDifficulty: 7,
            note: "\(marker) 示例今日状态：用于演示趋势与复查摘要。"
        ))
        modelContext.insert(DailyCheckIn(
            date: day1,
            moodScore: 6,
            anxietyScore: 4,
            energyScore: 5,
            sleepHours: 7.2,
            sleepQuality: 6,
            bodyStatus: "正常",
            startupDifficulty: 5,
            note: "\(marker) 示例今日状态。"
        ))
        modelContext.insert(DailyCheckIn(
            date: day0,
            moodScore: 5,
            anxietyScore: 7,
            energyScore: 3,
            sleepHours: 5.8,
            sleepQuality: 4,
            bodyStatus: "头痛",
            startupDifficulty: 8,
            note: "\(marker) 示例今日状态。"
        ))

        modelContext.insert(AnxietyEpisode(
            startTime: day0.addingTimeInterval(14 * 3_600),
            intensity: 8,
            symptoms: ["心慌", "胸闷"],
            triggers: ["学习", "任务太大"],
            copingActions: ["暂停学习", "喝水"],
            medicationTaken: false,
            note: "\(marker) 示例焦虑发作记录。"
        ))
        modelContext.insert(AnxietyEpisode(
            startTime: day2.addingTimeInterval(21 * 3_600),
            intensity: 6,
            symptoms: ["想哭", "呼吸急促"],
            triggers: ["睡眠不足"],
            copingActions: ["睡觉", "找家人"],
            medicationTaken: false,
            note: "\(marker) 示例焦虑发作记录。"
        ))

        modelContext.insert(MedicationLog(
            time: day1.addingTimeInterval(22 * 3_600),
            medicineName: "按医嘱药物",
            doseText: "按医嘱",
            reason: "医生安排",
            sedationLevel: 5,
            sedationDurationHours: 3,
            sideEffects: ["困倦"],
            note: "\(marker) 示例用药记录，仅用于演示，不代表建议。"
        ))

        modelContext.insert(StudyFrictionLog(
            time: day0.addingTimeInterval(9 * 3_600),
            subject: "数学",
            plannedTask: "完成一小节错题整理",
            frictionTypes: ["任务太大", "害怕落后"],
            minimumNextStep: "只打开错题本",
            completedMinimumStep: true,
            note: "\(marker) 示例启动困难记录。"
        ))
        modelContext.insert(StudyFrictionLog(
            time: day1.addingTimeInterval(10 * 3_600),
            subject: "英语",
            plannedTask: "背 10 个单词",
            frictionTypes: ["身体困", "手机分心"],
            minimumNextStep: "只写下今天要背的 3 个词",
            completedMinimumStep: false,
            note: "\(marker) 示例启动困难记录。"
        ))

        try? modelContext.save()
    }

    static func deleteSampleData(
        modelContext: ModelContext,
        checkIns: [DailyCheckIn],
        episodes: [AnxietyEpisode],
        medications: [MedicationLog],
        frictions: [StudyFrictionLog]
    ) {
        checkIns.filter(isSample).forEach(modelContext.delete)
        episodes.filter(isSample).forEach(modelContext.delete)
        medications.filter(isSample).forEach(modelContext.delete)
        frictions.filter(isSample).forEach(modelContext.delete)
        try? modelContext.save()
    }

    private static func isSample(_ checkIn: DailyCheckIn) -> Bool {
        checkIn.note.contains(marker)
    }

    private static func isSample(_ episode: AnxietyEpisode) -> Bool {
        episode.note.contains(marker)
    }

    private static func isSample(_ medication: MedicationLog) -> Bool {
        medication.note.contains(marker)
    }

    private static func isSample(_ friction: StudyFrictionLog) -> Bool {
        friction.note.contains(marker)
    }
}
