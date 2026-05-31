import Foundation

// MARK: - SmartDefaultsService（A6 智能默认值 / 契约 WS-4.5）
// 纯函数、无 IO、无平台依赖，便于单测（守 R11）。
// 依据「当前时间 + 历史记录 + 上次输入」推断各记录表单的预填值，降低难受时填表摩擦。
// 原则：
//   ① 只给「合理起点」，绝不锁死——用户可随意改（不违 R8，分数默认不驱动行为指令）。
//   ② 无历史时回退到中性默认（分数 5、夜间睡眠等），与现有 init 默认值口径一致。
//   ③ 时间判断走传入的 calendar，可注入固定 calendar 做确定性测试。

enum SmartDefaultsService {

    // 一天的时段划分，用于按时间推断默认值。
    enum TimeOfDay: Equatable {
        case earlyMorning // 凌晨 [0,5)
        case morning      // 上午 [5,12)
        case afternoon    // 下午 [12,18)
        case evening      // 傍晚 [18,22)
        case night        // 深夜 [22,24)
    }

    // 历史均值取样条数：只看最近若干条，避免久远数据拖累「最近习惯」。
    static let historyWindow = 5

    static func timeOfDay(at date: Date, calendar: Calendar = .current) -> TimeOfDay {
        let hour = calendar.component(.hour, from: date)
        switch hour {
        case 0..<5: return .earlyMorning
        case 5..<12: return .morning
        case 12..<18: return .afternoon
        case 18..<22: return .evening
        default: return .night
        }
    }

    // MARK: - 通用小工具

    // 取最近 historyWindow 条做众数（出现最多者），并列时取最近一条（数组首个，调用方按时间降序传入）。
    // 空输入返回 nil，调用方回退到中性默认。
    static func mostFrequent<T: Hashable>(_ values: [T]) -> T? {
        let window = Array(values.prefix(historyWindow))
        guard !window.isEmpty else { return nil }
        var counts: [T: Int] = [:]
        for v in window { counts[v, default: 0] += 1 }
        // 先按出现次数，次数相同时保留更靠前（更近）的——用首次出现的索引当 tie-breaker。
        var firstIndex: [T: Int] = [:]
        for (i, v) in window.enumerated() where firstIndex[v] == nil { firstIndex[v] = i }
        return counts.max { lhs, rhs in
            if lhs.value != rhs.value { return lhs.value < rhs.value }
            return (firstIndex[lhs.key] ?? 0) > (firstIndex[rhs.key] ?? 0)
        }?.key
    }

    // MARK: - 用药记录（MedicationLog）

    struct MedicationDefaults: Equatable {
        var medicineName: String
        var doseText: String
        var reason: String
    }

    // 用药默认值：药名/剂量取最近一次输入（同一种药常连续吃）；原因按时段——睡前时段默认「睡前」，否则取上次。
    // 传入的 logs 须按时间降序（最近在前）。
    static func medicationDefaults(
        recentLogs logs: [MedicationLog],
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> MedicationDefaults {
        let last = logs.first
        let name = last?.medicineName ?? ""
        let dose = last?.doseText ?? "按医嘱"
        let reason: String
        switch timeOfDay(at: now, calendar: calendar) {
        case .night, .evening:
            // 傍晚/深夜常是睡前服药，给「睡前」起点。
            reason = "睡前"
        default:
            reason = last?.reason ?? "医生安排"
        }
        return MedicationDefaults(medicineName: name, doseText: dose, reason: reason)
    }

    // MARK: - 睡眠记录（SleepSession）

    // 睡眠类型默认值：白天（上午/下午）默认「午睡」，夜间/凌晨默认「夜间睡眠」。
    static func sleepTypeDefault(now: Date = Date(), calendar: Calendar = .current) -> String {
        switch timeOfDay(at: now, calendar: calendar) {
        case .morning, .afternoon:
            return "午睡"
        default:
            return "夜间睡眠"
        }
    }

    // MARK: - 每日状态（DailyCheckIn）

    struct CheckInDefaults: Equatable {
        var moodScore: Int
        var anxietyScore: Int
        var energyScore: Int
        var sleepHours: Double
        var sleepQuality: Int
        var startupDifficulty: Int
    }

    // 每日状态默认值：各分数取最近 historyWindow 条的四舍五入均值，无历史回退中性 5 / 7 小时。
    // 让「今天和最近差不多」成为起点，用户只改变化的项。分数仅作输入起点，不驱动任何行为建议（守 R8）。
    static func checkInDefaults(recentCheckIns checkIns: [DailyCheckIn]) -> CheckInDefaults {
        let window = Array(checkIns.prefix(historyWindow))
        guard !window.isEmpty else {
            return CheckInDefaults(moodScore: 5, anxietyScore: 5, energyScore: 5, sleepHours: 7, sleepQuality: 5, startupDifficulty: 5)
        }
        func avgInt(_ keyPath: (DailyCheckIn) -> Int) -> Int {
            let sum = window.reduce(0) { $0 + keyPath($1) }
            return Int((Double(sum) / Double(window.count)).rounded())
        }
        let sleepHours = (window.reduce(0.0) { $0 + $1.sleepHours } / Double(window.count) * 10).rounded() / 10
        return CheckInDefaults(
            moodScore: avgInt { $0.moodScore },
            anxietyScore: avgInt { $0.anxietyScore },
            energyScore: avgInt { $0.energyScore },
            sleepHours: sleepHours,
            sleepQuality: avgInt { $0.sleepQuality },
            startupDifficulty: avgInt { $0.startupDifficulty }
        )
    }

    // MARK: - 启动困难（StudyFrictionLog）

    // 最小下一步默认值：取最近一次用过的最小动作（习惯延续），无历史回退「只打开书」。
    static func minimumNextStepDefault(recentLogs logs: [StudyFrictionLog]) -> String {
        let recent = logs.prefix(historyWindow)
            .map { $0.minimumNextStep.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        return mostFrequent(recent) ?? "只打开书"
    }
}
