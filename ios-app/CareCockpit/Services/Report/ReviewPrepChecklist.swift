import Foundation

// C7 复查前准备：引导整理材料的简单 checklist + 复查前提醒（复用 LocalNotificationManager 的 doctorVisitReminder）。
// checklist 是固定的准备步骤 + 按近期数据动态补的提示，全部纯文本、可勾选、内存态（不进备份）。
struct ReviewPrepItem: Identifiable, Equatable {
    let id: String
    let text: String
    var isDone: Bool

    init(id: String, text: String, isDone: Bool = false) {
        self.id = id
        self.text = text
        self.isDone = isDone
    }
}

enum ReviewPrepChecklist {
    // 生成复查前准备清单。data 用于按近期记录补动态条目（如有用药则提醒带上用量历史）。
    static func items(for data: ReportData, hasDoctorVisitReminder: Bool) -> [ReviewPrepItem] {
        var items: [ReviewPrepItem] = [
            ReviewPrepItem(id: "prep-packet", text: "生成并导出这段时间的复查包"),
            ReviewPrepItem(id: "prep-questions", text: "勾选好想问医生的问题清单"),
            ReviewPrepItem(id: "prep-symptoms", text: "回想最近最影响你的状态，记下来"),
            ReviewPrepItem(id: "prep-card", text: "带上医保卡 / 就诊卡和既往病历")
        ]

        if data.medicationCount > 0 {
            items.append(ReviewPrepItem(id: "prep-dose", text: "整理好用药记录和用量变化，方便和医生核对"))
        }
        if data.sleepStats.sessionCount > 0 {
            items.append(ReviewPrepItem(id: "prep-sleep", text: "把睡眠和白天状态的变化整理一下"))
        }
        if data.episodeCount > 0 {
            items.append(ReviewPrepItem(id: "prep-episode", text: "标记几次印象最深的发作，方便具体描述"))
        }

        if !hasDoctorVisitReminder {
            items.append(ReviewPrepItem(id: "prep-reminder", text: "设置复查前提醒，免得临时手忙脚乱"))
        }

        return items
    }

    // 这些准备步骤都不是医疗指令，纯属整理材料（守 R8：不驱动行为）。
    static let footerNote = "这些只是帮你整理复查材料的小步骤，不是医疗建议。"
}
