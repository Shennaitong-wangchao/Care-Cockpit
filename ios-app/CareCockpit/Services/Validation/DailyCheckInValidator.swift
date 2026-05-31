import Foundation

enum DailyCheckInValidator {
    static func validate(
        moodScore: Int,
        anxietyScore: Int,
        energyScore: Int,
        sleepHours: Double,
        sleepQuality: Int,
        startupDifficulty: Int,
        note: String
    ) -> [ValidationMessage] {
        var messages: [ValidationMessage] = []

        if !isScore(moodScore) || !isScore(anxietyScore) || !isScore(energyScore) || !isScore(sleepQuality) || !isScore(startupDifficulty) {
            messages.append(.error("分数要在 0 到 10 之间。"))
        }

        if !(0...24).contains(sleepHours) {
            messages.append(.error("睡眠时长要在 0 到 24 小时之间。"))
        }

        if note.count > 2_000 {
            messages.append(.warning("备注有点长，可以先保存，复诊前再精简也来得及。"))
        }

        return messages
    }

    private static func isScore(_ value: Int) -> Bool {
        (0...10).contains(value)
    }
}

