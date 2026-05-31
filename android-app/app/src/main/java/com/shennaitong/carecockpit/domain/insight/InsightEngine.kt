package com.shennaitong.carecockpit.domain.insight

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.service.SleepSessionAggregator
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor

// Wave 2 洞察引擎（纯函数，AD2）。对应 iOS InsightEngine，逐条实现 docs/INSIGHT_SPEC.md §4 规则。
// 铁律：无 IO / 无副作用 / 无平台依赖；同输入同输出；不命中不出卡（可降级）。
// 文案不在这里——引擎只产出 templateId + params，展示层用 InsightTemplates 渲染（R5：绝不自由造句）。
//
// 双端对齐要点（R9，与 iOS 必须逐位一致）：
//  - 归日：睡眠复用 SleepSessionAggregator.attributionDate；发作/用药/学习按时间戳取 zone 下的 LocalDate；状态按 date。
//  - 中位数：奇数取中值、偶数取中间两数 /2.0（IEEE 754 双端同位）。
//  - 阈值：一律乘法比较（x < M*0.85 等），不预先取整，避免取整漂移（§6）。
//  - 小时取整：分钟/60 保留 1 位 half-up，且用「整数十分位」拼串，规避 locale 小数点差异。
//  - 排序：category 优先级 -> windowStart 倒序 -> templateId 字典序（§5）。
object InsightEngine {

    // ---- 规则常量（与 SPEC §4 写死的阈值一一对应，双端同值）----
    private const val COOC_WINDOW_DAYS = 30          // 共现统计窗：含今天往前 30 天
    private const val COOC_MIN_SLEEP_DAYS = 7        // 出共现卡所需的「有睡眠数据的日子」下限
    private const val COOC_SHORT_FACTOR = 0.85       // 低于个人中位 15% 视为「睡眠短的夜」
    private const val COOC_MIN_HITS = 3              // 共现命中天数下限

    private const val WEEK_DAYS = 7                  // 近一周窗：含今天往前 7 天
    private const val BASE_WINDOW_DAYS = 30          // 基线窗
    private const val BASE_MIN_ACTIVE_DAYS = 10      // 基线最少需要的「有任意记录的日子」
    private const val BASE_CALMER_FACTOR = 0.7       // c7 < avg7*0.7 -> 更安静
    private const val BASE_BUSIER_FACTOR = 1.3       // c7 > avg7*1.3 -> 更吵

    private val STREAK_MILESTONES = listOf(7, 14, 30, 60, 100) // 恰好命中其一才出连续记录卡

    // 模板键（与 InsightTemplates / SPEC 完全一致）。
    private const val T_SLEEP_ANXIETY = "cooccurrence.sleep_anxiety"
    private const val T_CALMER = "baseline.calmer_week"
    private const val T_BUSIER = "baseline.busier_week"
    private const val T_WEEKLY = "descriptive.weekly_summary"
    private const val T_STREAK = "descriptive.streak"

    // 纯函数入口：输入记录快照 + today + zone，输出排序去重后的卡片列表（§4-§5）。
    fun generate(input: InsightInput): List<InsightCard> {
        val cards = ArrayList<InsightCard>()

        ruleCooccurrenceSleepAnxiety(input)?.let { cards.add(it) }
        ruleBaselineWeek(input)?.let { cards.add(it) }
        ruleWeeklySummary(input)?.let { cards.add(it) }
        ruleStreakMilestone(input)?.let { cards.add(it) }

        return sortAndDedupe(cards)
    }

    // ---- §5 排序与去重 ----
    // category 优先级升序 -> windowStart 倒序 -> templateId 字典序；再按 id 去重。
    private fun sortAndDedupe(cards: List<InsightCard>): List<InsightCard> {
        val sorted = cards.sortedWith(
            compareBy<InsightCard> { it.category.priority }
                .thenByDescending { it.windowStart }
                .thenBy { it.templateId }
        )
        return sorted.distinctBy { it.id }
    }

    // =====================================================================
    // R-COOC-1 睡眠短 × 焦虑发作 共现（最高合规风险，模板 cooccurrence.sleep_anxiety）
    // =====================================================================
    private fun ruleCooccurrenceSleepAnxiety(input: InsightInput): InsightCard? {
        val zone = input.zone
        val windowStart = input.today.minusDays((COOC_WINDOW_DAYS - 1).toLong()) // 闭区间 [today-29, today]
        val windowEnd = input.today

        // 窗内每个「睡眠归属日」的当日总有效睡眠分钟（按归属日聚合）。
        val sleepByDay = HashMap<LocalDate, Int>()
        for (s in input.sleeps) {
            val day = SleepSessionAggregator.attributionDate(s, zone)
            if (day.isBefore(windowStart) || day.isAfter(windowEnd)) continue
            val minutes = s.effectiveDurationMinutes ?: continue
            sleepByDay[day] = (sleepByDay[day] ?: 0) + minutes
        }
        // min 7 个有睡眠数据的日子，否则不出卡。
        if (sleepByDay.size < COOC_MIN_SLEEP_DAYS) return null

        // 个人睡眠基线：这些日值的中位数 M。
        val m = median(sleepByDay.values.map { it.toDouble() })

        // 全量发作日集合（按 startTime 归日，不限窗，用于 ±1 天命中判断）。
        val episodeDays = input.episodes
            .map { it.startTime.atZone(zone).toLocalDate() }
            .toHashSet()

        // 「睡眠短的夜」：该归属日总睡眠 < M*0.85（乘法比较，不预先取整，避免漂移 §6）。
        // 命中：该短夜的 d-1/d/d+1 任一是发作日。统计命中天数。
        var hits = 0
        for ((day, minutes) in sleepByDay) {
            val isShort = minutes.toDouble() < m * COOC_SHORT_FACTOR
            if (!isShort) continue
            val nearEpisode = episodeDays.contains(day.minusDays(1)) ||
                episodeDays.contains(day) ||
                episodeDays.contains(day.plusDays(1))
            if (nearEpisode) hits++
        }

        if (hits < COOC_MIN_HITS) return null

        return InsightCard(
            id = InsightCard.makeId(T_SLEEP_ANXIETY, windowStart),
            templateId = T_SLEEP_ANXIETY,
            category = InsightCategory.COOCCURRENCE,
            windowStart = windowStart,
            windowEnd = windowEnd,
            involvedTypes = listOf(InsightDataType.SLEEP, InsightDataType.ANXIETY),
            params = mapOf("nights" to hits.toString())
        )
    }

    // =====================================================================
    // R-BASE-1 本周比平时安静/吵（模板 baseline.calmer_week / baseline.busier_week）
    // =====================================================================
    private fun ruleBaselineWeek(input: InsightInput): InsightCard? {
        val zone = input.zone
        val weekStart = input.today.minusDays((WEEK_DAYS - 1).toLong())   // [today-6, today]
        val baseStart = input.today.minusDays((BASE_WINDOW_DAYS - 1).toLong()) // [today-29, today]
        val today = input.today

        // 近 7 天发作次数 c7。
        val c7 = input.episodes.count { ep ->
            val d = ep.startTime.atZone(zone).toLocalDate()
            !d.isBefore(weekStart) && !d.isAfter(today)
        }

        // 近 30 天发作总数。
        val base30 = input.episodes.count { ep ->
            val d = ep.startTime.atZone(zone).toLocalDate()
            !d.isBefore(baseStart) && !d.isAfter(today)
        }

        // min：30 天内有任意记录的日子 >= 10，否则不出。
        val activeDays = recordDaysInWindow(input, baseStart, today).size
        if (activeDays < BASE_MIN_ACTIVE_DAYS) return null

        // 周均基线 avg7 = 30 天总数 / 30 * 7（乘除用 Double，不预先取整）。
        val avg7 = base30.toDouble() / BASE_WINDOW_DAYS.toDouble() * WEEK_DAYS.toDouble()

        val templateId: String = when {
            c7.toDouble() < avg7 * BASE_CALMER_FACTOR -> T_CALMER
            c7.toDouble() > avg7 * BASE_BUSIER_FACTOR -> T_BUSIER
            else -> return null // 常态区间不打扰。
        }

        return InsightCard(
            id = InsightCard.makeId(templateId, weekStart),
            templateId = templateId,
            category = InsightCategory.BASELINE,
            windowStart = weekStart,
            windowEnd = today,
            // 基线规则只关乎发作记录。
            involvedTypes = listOf(InsightDataType.ANXIETY),
            params = mapOf("n" to c7.toString())
        )
    }

    // =====================================================================
    // R-DESC-1 本周描述性概览（模板 descriptive.weekly_summary）
    // =====================================================================
    private fun ruleWeeklySummary(input: InsightInput): InsightCard? {
        val zone = input.zone
        val weekStart = input.today.minusDays((WEEK_DAYS - 1).toLong())
        val today = input.today

        // 窗内各类型的记录归日集合。
        val checkInDays = input.checkIns
            .map { it.date.atZone(zone).toLocalDate() }
            .filter { inClosed(it, weekStart, today) }
        val episodeDays = input.episodes
            .map { it.startTime.atZone(zone).toLocalDate() }
            .filter { inClosed(it, weekStart, today) }
        val medDays = input.medications
            .map { it.time.atZone(zone).toLocalDate() }
            .filter { inClosed(it, weekStart, today) }
        val frictionDays = input.frictions
            .map { it.time.atZone(zone).toLocalDate() }
            .filter { inClosed(it, weekStart, today) }

        // 睡眠按归属日聚合（窗内），用于平均每日睡眠小时数。
        val sleepByDay = HashMap<LocalDate, Int>()
        for (s in input.sleeps) {
            val day = SleepSessionAggregator.attributionDate(s, zone)
            if (!inClosed(day, weekStart, today)) continue
            val minutes = s.effectiveDurationMinutes ?: continue
            sleepByDay[day] = (sleepByDay[day] ?: 0) + minutes
        }

        // 无条件生成，但窗内须有 >=1 条任意记录，否则不出。
        val hasAny = checkInDays.isNotEmpty() || episodeDays.isNotEmpty() ||
            medDays.isNotEmpty() || frictionDays.isNotEmpty() || sleepByDay.isNotEmpty()
        if (!hasAny) return null

        val n = episodeDays.size      // 发作次数（窗内记录条数）
        val m = medDays.size          // 用药次数
        // h：有睡眠记录的天的平均每日睡眠小时数（1 位小数 half-up）；无睡眠数据则 "—"。
        val h: String = if (sleepByDay.isEmpty()) {
            "—"
        } else {
            val avgMinutes = sleepByDay.values.sum().toDouble() / sleepByDay.size.toDouble()
            formatHoursOneDecimal(avgMinutes)
        }

        // involvedTypes 按实际有数据的类型填（canonical 顺序）。
        val involved = ArrayList<String>()
        if (sleepByDay.isNotEmpty()) involved.add(InsightDataType.SLEEP)
        if (episodeDays.isNotEmpty()) involved.add(InsightDataType.ANXIETY)
        if (medDays.isNotEmpty()) involved.add(InsightDataType.MEDICATION)
        if (checkInDays.isNotEmpty()) involved.add(InsightDataType.CHECKIN)
        if (frictionDays.isNotEmpty()) involved.add(InsightDataType.FRICTION)

        return InsightCard(
            id = InsightCard.makeId(T_WEEKLY, weekStart),
            templateId = T_WEEKLY,
            category = InsightCategory.DESCRIPTIVE,
            windowStart = weekStart,
            windowEnd = today,
            involvedTypes = involved,
            params = mapOf(
                "n" to n.toString(),
                "h" to h,
                "m" to m.toString()
            )
        )
    }

    // =====================================================================
    // R-DESC-2 记录连续性里程碑（模板 descriptive.streak）
    // =====================================================================
    private fun ruleStreakMilestone(input: InsightInput): InsightCard? {
        val today = input.today
        // 全量「记录日」集合。
        val allDays = recordDaysAll(input)
        if (allDays.isEmpty()) return null

        // 从 today 往回数连续记录天数；today 无记录则 streak=0。
        var streak = 0
        var cursor = today
        while (allDays.contains(cursor)) {
            streak++
            cursor = cursor.minusDays(1)
        }

        // 恰好命中里程碑之一才出卡（避免天天弹）。
        if (streak !in STREAK_MILESTONES) return null

        val streakStart = today.minusDays((streak - 1).toLong()) // 主时间窗起始 = 连续段第一天
        return InsightCard(
            id = InsightCard.makeId(T_STREAK, streakStart),
            templateId = T_STREAK,
            category = InsightCategory.DESCRIPTIVE,
            windowStart = streakStart,
            windowEnd = today,
            // 里程碑关乎「记录」这件事本身，按连续段内实际有数据的类型填（canonical 顺序）。
            involvedTypes = recordTypesInWindow(input, streakStart, today),
            params = mapOf("days" to streak.toString())
        )
    }

    // =====================================================================
    // 共享工具
    // =====================================================================

    // 闭区间判断 [start, end]。
    private fun inClosed(d: LocalDate, start: LocalDate, end: LocalDate): Boolean =
        !d.isBefore(start) && !d.isAfter(end)

    // 中位数：奇数取中值；偶数取中间两数 /2.0（IEEE 754，双端同位）。入参非空。
    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val n = sorted.size
        val mid = n / 2
        return if (n % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        }
    }

    // 分钟 -> 小时，保留 1 位 half-up，拼成「整数.十分位」字符串，规避 locale 小数点差异（§6）。
    private fun formatHoursOneDecimal(minutes: Double): String {
        val tenths = floor(minutes / 60.0 * 10.0 + 0.5).toLong() // half-up 到十分位
        val intPart = tenths / 10
        val frac = tenths % 10
        return "$intPart.$frac"
    }

    // 某类型记录的归日（用于 record-day 计算）。
    private fun checkInDay(c: DailyCheckIn, zone: ZoneId): LocalDate = c.date.atZone(zone).toLocalDate()
    private fun episodeDay(e: AnxietyEpisode, zone: ZoneId): LocalDate = e.startTime.atZone(zone).toLocalDate()
    private fun medicationDay(m: MedicationLog, zone: ZoneId): LocalDate = m.time.atZone(zone).toLocalDate()
    private fun frictionDay(f: StudyFrictionLog, zone: ZoneId): LocalDate = f.time.atZone(zone).toLocalDate()

    // 全量「记录日」集合（任意类型有记录的天）。睡眠用归属日，其余按各自时间戳。
    private fun recordDaysAll(input: InsightInput): HashSet<LocalDate> {
        val zone = input.zone
        val days = HashSet<LocalDate>()
        input.checkIns.forEach { days.add(checkInDay(it, zone)) }
        input.episodes.forEach { days.add(episodeDay(it, zone)) }
        input.medications.forEach { days.add(medicationDay(it, zone)) }
        input.frictions.forEach { days.add(frictionDay(it, zone)) }
        input.sleeps.forEach { days.add(SleepSessionAggregator.attributionDate(it, zone)) }
        return days
    }

    // 窗内「记录日」集合（任意类型）。
    private fun recordDaysInWindow(input: InsightInput, start: LocalDate, end: LocalDate): HashSet<LocalDate> {
        val days = HashSet<LocalDate>()
        for (d in recordDaysAll(input)) {
            if (inClosed(d, start, end)) days.add(d)
        }
        return days
    }

    // 窗内实际出现数据的类型（canonical 顺序）。
    private fun recordTypesInWindow(input: InsightInput, start: LocalDate, end: LocalDate): List<String> {
        val zone = input.zone
        val hasSleep = input.sleeps.any { inClosed(SleepSessionAggregator.attributionDate(it, zone), start, end) }
        val hasAnxiety = input.episodes.any { inClosed(episodeDay(it, zone), start, end) }
        val hasMed = input.medications.any { inClosed(medicationDay(it, zone), start, end) }
        val hasCheckIn = input.checkIns.any { inClosed(checkInDay(it, zone), start, end) }
        val hasFriction = input.frictions.any { inClosed(frictionDay(it, zone), start, end) }
        val result = ArrayList<String>()
        if (hasSleep) result.add(InsightDataType.SLEEP)
        if (hasAnxiety) result.add(InsightDataType.ANXIETY)
        if (hasMed) result.add(InsightDataType.MEDICATION)
        if (hasCheckIn) result.add(InsightDataType.CHECKIN)
        if (hasFriction) result.add(InsightDataType.FRICTION)
        return result
    }
}
