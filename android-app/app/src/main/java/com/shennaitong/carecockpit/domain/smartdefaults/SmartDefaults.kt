package com.shennaitong.carecockpit.domain.smartdefaults

import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

// A6 智能默认值（契约 WS-4.5）。纯函数、无 IO、无平台依赖，便于单测（守 R11）。
// 逐函数对齐 iOS Services/SmartDefaults/SmartDefaultsService.swift（R9 双端行为对齐）。
// 依据「当前时间 + 历史记录 + 上次输入」推断各记录表单的预填值，降低难受时填表摩擦。
// 原则：
//   ① 只给「合理起点」，绝不锁死——用户可随意改（不违 R8，分数默认不驱动行为指令）。
//   ② 无历史时回退到中性默认（分数 5、夜间睡眠等），与现有表单默认值口径一致。
//   ③ 时间判断走传入的时区，可注入固定时区做确定性测试。
object SmartDefaultsService {

    // 一天的时段划分，用于按时间推断默认值（与 iOS TimeOfDay 逐项对齐）。
    enum class TimeOfDay {
        EARLY_MORNING, // 凌晨 [0,5)
        MORNING,       // 上午 [5,12)
        AFTERNOON,     // 下午 [12,18)
        EVENING,       // 傍晚 [18,22)
        NIGHT          // 深夜 [22,24)
    }

    // 历史均值/众数取样条数：只看最近若干条，避免久远数据拖累「最近习惯」（对齐 iOS historyWindow）。
    const val HISTORY_WINDOW = 5

    fun timeOfDay(at: Instant, zone: ZoneId = ZoneId.systemDefault()): TimeOfDay {
        val hour = at.atZone(zone).hour
        return when (hour) {
            in 0..4 -> TimeOfDay.EARLY_MORNING
            in 5..11 -> TimeOfDay.MORNING
            in 12..17 -> TimeOfDay.AFTERNOON
            in 18..21 -> TimeOfDay.EVENING
            else -> TimeOfDay.NIGHT
        }
    }

    // 取最近 HISTORY_WINDOW 条做众数（出现最多者），并列时取更近一条（数组首个，调用方按时间降序传入）。
    // 空输入返回 null，调用方回退中性默认。逐行对齐 iOS mostFrequent。
    fun <T> mostFrequent(values: List<T>): T? {
        val window = values.take(HISTORY_WINDOW)
        if (window.isEmpty()) return null
        val counts = HashMap<T, Int>()
        for (v in window) counts[v] = (counts[v] ?: 0) + 1
        // 并列时保留更靠前（更近）的——用首次出现的索引当 tie-breaker。
        val firstIndex = HashMap<T, Int>()
        for ((i, v) in window.withIndex()) if (!firstIndex.containsKey(v)) firstIndex[v] = i
        return window.distinct().maxWithOrNull { lhs, rhs ->
            val cl = counts[lhs] ?: 0
            val cr = counts[rhs] ?: 0
            if (cl != cr) {
                cl.compareTo(cr)
            } else {
                // 索引更小（更近）的视为「更大」，被 max 选中。
                (firstIndex[rhs] ?: 0).compareTo(firstIndex[lhs] ?: 0)
            }
        }
    }

    // ---- 用药记录（MedicationLog）----
    data class MedicationDefaults(
        val medicineName: String,
        val doseText: String,
        val reason: String
    )

    // 用药默认值：药名/剂量取最近一次输入（同种药常连续吃）；原因按时段——睡前时段默认「睡前」，否则取上次。
    // 传入的 logs 须按时间降序（最近在前）。逐行对齐 iOS medicationDefaults。
    fun medicationDefaults(
        recentLogs: List<MedicationLog>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): MedicationDefaults {
        val last = recentLogs.firstOrNull()
        val name = last?.medicineName ?: ""
        val dose = last?.doseText ?: "按医嘱"
        val reason = when (timeOfDay(now, zone)) {
            TimeOfDay.NIGHT, TimeOfDay.EVENING -> "睡前"
            else -> last?.reason ?: "医生安排"
        }
        return MedicationDefaults(medicineName = name, doseText = dose, reason = reason)
    }

    // ---- 睡眠记录（SleepSession）----
    // 睡眠类型默认值：白天（上午/下午）默认「午睡」，夜间/凌晨默认「夜间睡眠」。对齐 iOS sleepTypeDefault。
    fun sleepTypeDefault(now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String =
        when (timeOfDay(now, zone)) {
            TimeOfDay.MORNING, TimeOfDay.AFTERNOON -> "午睡"
            else -> "夜间睡眠"
        }

    // ---- 每日状态（DailyCheckIn）----
    data class CheckInDefaults(
        val moodScore: Int,
        val anxietyScore: Int,
        val energyScore: Int,
        val sleepHours: Double,
        val sleepQuality: Int,
        val startupDifficulty: Int
    )

    // 每日状态默认值：各分数取最近 HISTORY_WINDOW 条的四舍五入均值，无历史回退中性 5 / 7 小时。
    // 分数仅作输入起点，不驱动任何行为建议（守 R8）。逐行对齐 iOS checkInDefaults。
    fun checkInDefaults(recentCheckIns: List<DailyCheckIn>): CheckInDefaults {
        val window = recentCheckIns.take(HISTORY_WINDOW)
        if (window.isEmpty()) {
            return CheckInDefaults(5, 5, 5, 7.0, 5, 5)
        }
        fun avgInt(selector: (DailyCheckIn) -> Int): Int {
            val sum = window.sumOf(selector)
            return (sum.toDouble() / window.size).roundToInt()
        }
        // 睡眠时长保留一位小数（与 iOS 同口径：均值 * 10 四舍五入 / 10）。
        val sleepHours = (window.sumOf { it.sleepHours } / window.size * 10).roundToInt() / 10.0
        return CheckInDefaults(
            moodScore = avgInt { it.moodScore },
            anxietyScore = avgInt { it.anxietyScore },
            energyScore = avgInt { it.energyScore },
            sleepHours = sleepHours,
            sleepQuality = avgInt { it.sleepQuality },
            startupDifficulty = avgInt { it.startupDifficulty }
        )
    }

    // ---- 启动困难（StudyFrictionLog）----
    // 最小下一步默认值：取最近常用动作（习惯延续），无历史回退「只打开书」。对齐 iOS minimumNextStepDefault。
    // 传入的 logs 须按时间降序（最近在前）。
    fun minimumNextStepDefault(recentLogs: List<StudyFrictionLog>): String {
        val recent = recentLogs.take(HISTORY_WINDOW)
            .map { it.minimumNextStep.trim() }
            .filter { it.isNotEmpty() }
        return mostFrequent(recent) ?: "只打开书"
    }
}
