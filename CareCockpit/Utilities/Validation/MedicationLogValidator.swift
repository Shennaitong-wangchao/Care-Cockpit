import Foundation

enum MedicationLogValidator {
    static func validate(
        medicineName: String,
        doseText: String,
        sedationLevel: Int,
        sedationDurationHoursText: String
    ) -> [ValidationMessage] {
        var messages: [ValidationMessage] = []

        if medicineName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            messages.append(.error("请填写药名，或写“按医嘱药物”。"))
        }

        if doseText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            messages.append(.error("请填写剂量，或写“按医嘱”。"))
        }

        if !(0...10).contains(sedationLevel) {
            messages.append(.error("镇静程度需要在 0 到 10 之间。"))
        }

        let trimmedDuration = sedationDurationHoursText.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmedDuration.isEmpty {
            guard let duration = Double(trimmedDuration), (0...48).contains(duration) else {
                messages.append(.error("镇静持续时间需要在 0 到 48 小时之间。"))
                return messages
            }
        }

        return messages
    }
}

