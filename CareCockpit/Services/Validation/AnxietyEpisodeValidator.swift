import Foundation

enum AnxietyEpisodeValidator {
    static func validate(
        startTime: Date,
        endTime: Date?,
        intensity: Int,
        symptoms: Set<String>,
        triggers: Set<String>,
        copingActions: Set<String>
    ) -> [ValidationMessage] {
        var messages: [ValidationMessage] = []

        if !(0...10).contains(intensity) {
            messages.append(.error("焦虑强度需要在 0 到 10 之间。"))
        }

        if let endTime, endTime < startTime {
            messages.append(.error("结束时间不能早于开始时间。"))
        }

        if symptoms.isEmpty && triggers.isEmpty && copingActions.isEmpty {
            messages.append(.warning("可以先保存，之后也能补充。"))
        }

        return messages
    }
}

