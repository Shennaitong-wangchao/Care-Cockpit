import Foundation

enum StudyFrictionValidator {
    static func validate(plannedTask: String, minimumNextStep: String) -> [ValidationMessage] {
        var messages: [ValidationMessage] = []

        if plannedTask.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            messages.append(.error("可以简单写原计划，例如“数学一小节”。"))
        }

        if minimumNextStep.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            messages.append(.error("请给自己留一个最小动作，例如“只打开书”。"))
        }

        return messages
    }
}

