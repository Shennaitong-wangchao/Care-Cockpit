import Foundation

enum SleepSessionValidator {
    static func validate(
        startTime: Date,
        endTime: Date?,
        durationMinutes: Int?,
        sleepQuality: Int,
        wakeEnergy: Int,
        wakeMood: Int,
        note: String
    ) -> [ValidationMessage] {
        var messages: [ValidationMessage] = []

        if let endTime, endTime < startTime {
            messages.append(.error("结束时间不能早于开始时间。"))
        }

        if let durationMinutes {
            if durationMinutes <= 0 {
                messages.append(.error("睡眠时长需要大于 0 分钟。"))
            }
            if durationMinutes > 24 * 60 {
                messages.append(.error("单次睡眠记录暂不建议超过 24 小时。"))
            }
        }

        if !isScore(sleepQuality) || !isScore(wakeEnergy) || !isScore(wakeMood) {
            messages.append(.error("睡眠质量、醒后精力和醒后情绪需要在 0 到 10 之间。"))
        }

        if note.count > 800 {
            messages.append(.warning("备注较长，可以保留重点事实，方便复查时快速阅读。"))
        }

        return messages
    }

    private static func isScore(_ value: Int) -> Bool {
        (0...10).contains(value)
    }
}
