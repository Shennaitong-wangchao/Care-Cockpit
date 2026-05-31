import Foundation

// MARK: - InsightEngine
// 纯函数洞察引擎（架构决策 AD2）：输入记录快照 + today + 时区，输出 [InsightCard]。
// 无 IO、无副作用、无平台依赖；同输入同输出（确定性）。
// 规则集、阈值、排序、取整严格按 docs/INSIGHT_SPEC.md。
// 红线：只摆共现、绝不连因果（R5/R6）；输出文案只能来自 InsightTemplates，引擎只填数值占位。
enum InsightEngine {
    // 连续记录里程碑命中值（SPEC §4 R-DESC-2）。恰好命中其一才出卡，避免天天弹。
    static let streakMilestones: Set<Int> = [7, 14, 30, 60, 100]

    // 入口：按规则集逐条生成，最后统一排序去重（SPEC §5）。
    static func generate(_ input: InsightInput) -> [InsightCard] {
        let calendar = makeCalendar(zone: input.zone)
        let index = DayIndex(input: input, calendar: calendar)

        var cards: [InsightCard] = []
        if let card = cooccurrenceSleepAnxiety(input, index: index, calendar: calendar) {
            cards.append(card)
        }
        if let card = baselineWeek(index: index, today: input.today, calendar: calendar) {
            cards.append(card)
        }
        if let card = weeklySummary(index: index, today: input.today, calendar: calendar) {
            cards.append(card)
        }
        if let card = recordingStreak(index: index, today: input.today, calendar: calendar) {
            cards.append(card)
        }
        return sortedDeduplicated(cards)
    }

    // 固定公历 + 输入时区的日历。归日、时间窗都用它，保证两端口径一致（R9）。
    private static func makeCalendar(zone: TimeZone) -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        return calendar
    }
}

// MARK: - DayIndex
// 把各类记录一次性归日并按 LocalDate 建索引，供各规则复用，避免重复遍历。
// 归日口径（SPEC §2）：
//   - 发作 episodes：按 startTime 归日；
//   - 用药 medications：按 time 归日；
//   - 睡眠 sleeps：用 SleepSessionAggregator.attributionDate（跨午夜归醒来日）；
//   - 打卡 checkIns：按 date 归日；学习摩擦 frictions：按 time 归日（仅用于「记录日」判定）。
private struct DayIndex {
    // 每个归属日的发作条数。
    let episodeCountByDay: [LocalDate: Int]
    // 每个归属日的用药条数。
    let medicationCountByDay: [LocalDate: Int]
    // 每个睡眠归属日的当日总有效睡眠分钟（SleepSessionAggregator.totalMinutes 按日聚合）。
    let sleepMinutesByDay: [LocalDate: Int]
    // 有打卡 / 学习摩擦记录的日子（服务 DESC-1 的 involvedTypes 判定）。
    let checkInDays: Set<LocalDate>
    let frictionDays: Set<LocalDate>
    // 任意一类记录出现过的日子（服务「记录日」「记录连续性」判定）。
    let recordedDays: Set<LocalDate>

    init(input: InsightInput, calendar: Calendar) {
        var episodeCount: [LocalDate: Int] = [:]
        var medicationCount: [LocalDate: Int] = [:]
        var sleepMinutes: [LocalDate: Int] = [:]
        var checkIns: Set<LocalDate> = []
        var frictions: Set<LocalDate> = []
        var recorded: Set<LocalDate> = []

        for episode in input.episodes {
            let day = LocalDate(date: episode.startTime, calendar: calendar)
            episodeCount[day, default: 0] += 1
            recorded.insert(day)
        }
        for medication in input.medications {
            let day = LocalDate(date: medication.time, calendar: calendar)
            medicationCount[day, default: 0] += 1
            recorded.insert(day)
        }
        for checkIn in input.checkIns {
            let day = LocalDate(date: checkIn.date, calendar: calendar)
            checkIns.insert(day)
            recorded.insert(day)
        }
        for friction in input.frictions {
            let day = LocalDate(date: friction.time, calendar: calendar)
            frictions.insert(day)
            recorded.insert(day)
        }
        // 睡眠先按归属日分组再求每日总分钟，跨午夜归醒来日（复用现有聚合器）。
        let grouped = SleepSessionAggregator.groupedByDay(input.sleeps, calendar: calendar)
        for (dayStart, sessions) in grouped {
            let day = LocalDate(date: dayStart, calendar: calendar)
            let minutes = SleepSessionAggregator.totalMinutes(sessions)
            sleepMinutes[day] = minutes
            recorded.insert(day)
        }

        self.episodeCountByDay = episodeCount
        self.medicationCountByDay = medicationCount
        self.sleepMinutesByDay = sleepMinutes
        self.checkInDays = checkIns
        self.frictionDays = frictions
        self.recordedDays = recorded
    }

    func episodeCount(on day: LocalDate) -> Int { episodeCountByDay[day] ?? 0 }
    func medicationCount(on day: LocalDate) -> Int { medicationCountByDay[day] ?? 0 }
    func hasEpisode(on day: LocalDate) -> Bool { (episodeCountByDay[day] ?? 0) > 0 }
    func isRecorded(on day: LocalDate) -> Bool { recordedDays.contains(day) }
}

// MARK: - 时间窗与格式化辅助（SPEC §4 窗口定义、§6 取整规则）
private extension InsightEngine {
    // 闭区间 [start, end] 的所有 LocalDate，按时间升序。
    static func days(from start: LocalDate, to end: LocalDate, calendar: Calendar) -> [LocalDate] {
        guard start <= end else { return [] }
        var result: [LocalDate] = []
        var cursor = start
        // 用 LocalDate.adding(days:) 逐日推进，避免直接对 Date 加减带来的时区漂移。
        while cursor <= end {
            result.append(cursor)
            cursor = cursor.adding(days: 1, calendar: calendar)
        }
        return result
    }

    // 中位数（SPEC §6）：奇数个取中间值；偶数个取中间两数均值。
    // 返回 Double 以承载偶数个时的 .5；阈值比较用乘法不预先取整，避免双端漂移。
    static func median(_ values: [Int]) -> Double? {
        guard !values.isEmpty else { return nil }
        let sorted = values.sorted()
        let count = sorted.count
        if count % 2 == 1 {
            return Double(sorted[count / 2])
        } else {
            let lower = sorted[count / 2 - 1]
            let upper = sorted[count / 2]
            return (Double(lower) + Double(upper)) / 2.0
        }
    }

    // 总分钟在若干天上的「平均每日睡眠小时数」，保留 1 位小数、四舍五入 half-up（SPEC §6）。
    // 用整数运算实现 half-up，绕开浮点 banker's rounding，双端逐位一致。
    // 推导：hours*10 = totalMinutes / (6 * days)；half-up = (totalMinutes + 3*days) / (6*days)。
    // 分母 6*days 恒为偶数，3*days 即分母一半的整数形式，加上它再整除即四舍五入。
    static func hoursString(totalMinutes: Int, overDays days: Int) -> String {
        guard days > 0 else { return "—" }
        let denom = 6 * days
        let tenths = (totalMinutes + 3 * days) / denom  // totalMinutes 非负
        let whole = tenths / 10
        let frac = tenths % 10
        return "\(whole).\(frac)"
    }
}

// MARK: - R-COOC-1 睡眠短 × 焦虑发作 共现（SPEC §4，模板 cooccurrence.sleep_anxiety）
private extension InsightEngine {
    static func cooccurrenceSleepAnxiety(
        _ input: InsightInput,
        index: DayIndex,
        calendar: Calendar
    ) -> InsightCard? {
        // 统计窗：today 往前 30 天，闭区间 [today-29, today]。
        let windowStart = input.today.adding(days: -29, calendar: calendar)
        let windowEnd = input.today
        let windowDays = days(from: windowStart, to: windowEnd, calendar: calendar)

        // 个人睡眠基线：窗内每个「有睡眠数据的归属日」的当日总分钟，取中位数 M。
        let sleepDayMinutes: [Int] = windowDays.compactMap { index.sleepMinutesByDay[$0] }
        // min 7 个有睡眠数据的日子，否则不出卡。
        guard sleepDayMinutes.count >= 7 else { return nil }
        guard let medianMinutes = median(sleepDayMinutes) else { return nil }

        // 「睡眠短的夜」：某归属日总睡眠 < M * 0.85（乘法比较，不预先取整）。
        let threshold = medianMinutes * 0.85
        let shortNights: Set<LocalDate> = Set(
            windowDays.filter { day in
                guard let minutes = index.sleepMinutesByDay[day] else { return false }
                return Double(minutes) < threshold
            }
        )

        // 共现命中：某「睡眠短的夜」d，在其 ±1 天内（d-1,d,d+1 任一）有发作日。
        var hits = 0
        for night in shortNights {
            let neighbors = [
                night.adding(days: -1, calendar: calendar),
                night,
                night.adding(days: 1, calendar: calendar)
            ]
            if neighbors.contains(where: { index.hasEpisode(on: $0) }) {
                hits += 1
            }
        }

        // 需 ≥ 3 个命中日。不命中不出卡，每窗最多 1 张。
        guard hits >= 3 else { return nil }

        return InsightCard(
            templateId: "cooccurrence.sleep_anxiety",
            category: .cooccurrence,
            windowStart: windowStart,
            windowEnd: windowEnd,
            involvedTypes: InsightDataType.sortedRawValues([.sleep, .anxiety]),
            params: ["nights": "\(hits)"]
        )
    }
}

// MARK: - R-BASE-1 本周比平时安静/吵（SPEC §4，模板 baseline.calmer_week / busier_week）
private extension InsightEngine {
    static func baselineWeek(
        index: DayIndex,
        today: LocalDate,
        calendar: Calendar
    ) -> InsightCard? {
        // 近 7 天发作次数 c7：闭区间 [today-6, today]。
        let weekStart = today.adding(days: -6, calendar: calendar)
        let weekDays = days(from: weekStart, to: today, calendar: calendar)
        let c7 = weekDays.reduce(0) { $0 + index.episodeCount(on: $1) }

        // 基线：近 30 天发作总数 / 30 * 7 = 周均 avg7。
        let baseStart = today.adding(days: -29, calendar: calendar)
        let baseDays = days(from: baseStart, to: today, calendar: calendar)
        let baseEpisodeTotal = baseDays.reduce(0) { $0 + index.episodeCount(on: $1) }
        // min：30 天内有 ≥10 天有任意记录，否则不出。
        let recordedInBase = baseDays.filter { index.isRecorded(on: $0) }.count
        guard recordedInBase >= 10 else { return nil }

        let avg7 = Double(baseEpisodeTotal) / 30.0 * 7.0

        // c7 < avg7 * 0.7 → calmer；c7 > avg7 * 1.3 → busier；否则常态区间不打扰。
        if Double(c7) < avg7 * 0.7 {
            return InsightCard(
                templateId: "baseline.calmer_week",
                category: .baseline,
                windowStart: weekStart,
                windowEnd: today,
                involvedTypes: InsightDataType.sortedRawValues([.anxiety]),
                params: ["n": "\(c7)"]
            )
        }
        if Double(c7) > avg7 * 1.3 {
            return InsightCard(
                templateId: "baseline.busier_week",
                category: .baseline,
                windowStart: weekStart,
                windowEnd: today,
                involvedTypes: InsightDataType.sortedRawValues([.anxiety]),
                params: ["n": "\(c7)"]
            )
        }
        return nil
    }
}

// MARK: - R-DESC-1 本周描述性概览（SPEC §4，模板 descriptive.weekly_summary）
private extension InsightEngine {
    static func weeklySummary(
        index: DayIndex,
        today: LocalDate,
        calendar: Calendar
    ) -> InsightCard? {
        // 窗 [today-6, today]。无条件生成（只要窗内有 ≥1 条任意记录）。
        let weekStart = today.adding(days: -6, calendar: calendar)
        let weekDays = days(from: weekStart, to: today, calendar: calendar)
        guard weekDays.contains(where: { index.isRecorded(on: $0) }) else { return nil }

        let episodeCount = weekDays.reduce(0) { $0 + index.episodeCount(on: $1) }
        let medicationCount = weekDays.reduce(0) { $0 + index.medicationCount(on: $1) }

        // h：有睡眠记录的天的平均每日睡眠小时；无睡眠数据则 h="—"。
        let sleepMinutesPerDay: [Int] = weekDays.compactMap { index.sleepMinutesByDay[$0] }
        let h: String
        if sleepMinutesPerDay.isEmpty {
            h = "—"
        } else {
            let total = sleepMinutesPerDay.reduce(0, +)
            h = hoursString(totalMinutes: total, overDays: sleepMinutesPerDay.count)
        }

        // involvedTypes 按窗内实际有数据的类型填。
        var types: Set<InsightDataType> = []
        for day in weekDays {
            if index.episodeCount(on: day) > 0 { types.insert(.anxiety) }
            if index.medicationCount(on: day) > 0 { types.insert(.medication) }
            if index.sleepMinutesByDay[day] != nil { types.insert(.sleep) }
            if index.checkInDays.contains(day) { types.insert(.checkin) }
            if index.frictionDays.contains(day) { types.insert(.friction) }
        }

        return InsightCard(
            templateId: "descriptive.weekly_summary",
            category: .descriptive,
            windowStart: weekStart,
            windowEnd: today,
            involvedTypes: InsightDataType.sortedRawValues(types),
            params: [
                "n": "\(episodeCount)",
                "h": h,
                "m": "\(medicationCount)"
            ]
        )
    }
}

// MARK: - R-DESC-2 记录连续性里程碑（SPEC §4，模板 descriptive.streak）
private extension InsightEngine {
    static func recordingStreak(
        index: DayIndex,
        today: LocalDate,
        calendar: Calendar
    ) -> InsightCard? {
        // 「记录日」= 当天有任意一类记录。从 today 往回数连续记录天数。
        // today 自身无记录 → 当前连续为 0，不命中任何里程碑。
        var streak = 0
        var cursor = today
        while index.isRecorded(on: cursor) {
            streak += 1
            cursor = cursor.adding(days: -1, calendar: calendar)
        }

        // 恰好命中 {7,14,30,60,100} 之一才出卡，避免天天弹。
        guard streakMilestones.contains(streak) else { return nil }

        // 窗起始 = 连续段的第一天（today - (streak-1)），窗末 = today。
        let windowStart = today.adding(days: -(streak - 1), calendar: calendar)
        return InsightCard(
            templateId: "descriptive.streak",
            category: .descriptive,
            windowStart: windowStart,
            windowEnd: today,
            involvedTypes: [],
            params: ["days": "\(streak)"]
        )
    }
}

// MARK: - 排序与去重（SPEC §5）
private extension InsightEngine {
    static func sortedDeduplicated(_ cards: [InsightCard]) -> [InsightCard] {
        // 先按 id 去重（id 含 templateId + 窗起始，天然唯一），保留首次出现。
        var seen: Set<String> = []
        let unique = cards.filter { seen.insert($0.id).inserted }

        // 排序：category 优先级（cooccurrence>baseline>descriptive），
        // 同类按 windowStart 倒序，再按 templateId 字典序。两端稳定一致。
        return unique.sorted { lhs, rhs in
            if lhs.category.sortPriority != rhs.category.sortPriority {
                return lhs.category.sortPriority < rhs.category.sortPriority
            }
            if lhs.windowStart != rhs.windowStart {
                return lhs.windowStart > rhs.windowStart  // 倒序
            }
            return lhs.templateId < rhs.templateId
        }
    }
}
