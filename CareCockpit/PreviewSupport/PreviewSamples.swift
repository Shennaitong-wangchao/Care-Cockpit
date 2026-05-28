import Foundation

enum PreviewSamples {
    static var checkIn: DailyCheckIn {
        DailyCheckIn(
            moodScore: 6,
            anxietyScore: 7,
            energyScore: 3,
            sleepHours: 6.5,
            sleepQuality: 5,
            bodyStatus: "药后困倦",
            startupDifficulty: 8,
            note: "今天启动比较慢，但完成了最小下一步。"
        )
    }

    static var episode: AnxietyEpisode {
        AnxietyEpisode(
            intensity: 8,
            symptoms: ["心慌", "胸闷"],
            triggers: ["学习", "任务太大"],
            copingActions: ["喝水", "找家人"],
            medicationTaken: false,
            note: "持续约二十分钟。"
        )
    }

    static var medication: MedicationLog {
        MedicationLog(
            medicineName: "按医嘱药物",
            doseText: "按医嘱",
            reason: "医生安排",
            sedationLevel: 4,
            sideEffects: ["困倦"]
        )
    }

    static var friction: StudyFrictionLog {
        StudyFrictionLog(
            subject: "数学",
            plannedTask: "整理错题",
            frictionTypes: ["任务太大", "身体困"],
            minimumNextStep: "只写标题",
            completedMinimumStep: true
        )
    }
}

