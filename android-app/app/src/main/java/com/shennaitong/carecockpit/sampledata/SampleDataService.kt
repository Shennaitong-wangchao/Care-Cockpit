package com.shennaitong.carecockpit.sampledata

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// 对应 iOS Services/SampleData/SampleDataService.swift。
// 产出示例数据（不直接落库），由 Repository 写入。识别/清除靠 note 里的 MARKER 与 sleep 的 isSampleData。
object SampleDataService {
    const val MARKER = "[SampleData]"

    data class SampleData(
        val checkIns: List<DailyCheckIn>,
        val episodes: List<AnxietyEpisode>,
        val medications: List<MedicationLog>,
        val frictions: List<StudyFrictionLog>,
        val sleepSessions: List<SleepSession>
    )

    fun makeSampleData(now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): SampleData {
        // day0/1/2 各自零点，对应 iOS calendar.startOfDay + 往前推天。
        val day0 = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        val day1 = day0.minus(1, ChronoUnit.DAYS)
        val day2 = day0.minus(2, ChronoUnit.DAYS)
        fun Instant.plusHours(h: Double): Instant = this.plusMillis((h * 3_600_000).toLong())

        val checkIns = listOf(
            DailyCheckIn(
                date = day2, moodScore = 5, anxietyScore = 6, energyScore = 4,
                sleepHours = 6.5, sleepQuality = 5, bodyStatus = "药后困倦",
                startupDifficulty = 7, note = "$MARKER 示例今日状态：用于演示趋势与复查包。"
            ),
            DailyCheckIn(
                date = day1, moodScore = 6, anxietyScore = 4, energyScore = 5,
                sleepHours = 7.2, sleepQuality = 6, bodyStatus = "正常",
                startupDifficulty = 5, note = "$MARKER 示例今日状态。"
            ),
            DailyCheckIn(
                date = day0, moodScore = 5, anxietyScore = 7, energyScore = 3,
                sleepHours = 5.8, sleepQuality = 4, bodyStatus = "头痛",
                startupDifficulty = 8, note = "$MARKER 示例今日状态。"
            )
        )

        val episodes = listOf(
            AnxietyEpisode(
                startTime = day0.plusHours(14.0), intensity = 8,
                symptoms = listOf("心慌", "胸闷"), triggers = listOf("学习", "任务太大"),
                copingActions = listOf("暂停学习", "喝水"), medicationTaken = false,
                note = "$MARKER 示例焦虑发作记录。"
            ),
            AnxietyEpisode(
                startTime = day2.plusHours(21.0), intensity = 6,
                symptoms = listOf("想哭", "呼吸急促"), triggers = listOf("睡眠不足"),
                copingActions = listOf("睡觉", "找家人"), medicationTaken = false,
                note = "$MARKER 示例焦虑发作记录。"
            )
        )

        val medications = listOf(
            MedicationLog(
                time = day1.plusHours(22.0), medicineName = "按医嘱药物", doseText = "按医嘱",
                reason = "医生安排", sedationLevel = 5, sedationDurationHours = 3.0,
                sideEffects = listOf("困倦"), note = "$MARKER 示例用药记录，仅用于演示，不代表建议。"
            )
        )

        val frictions = listOf(
            StudyFrictionLog(
                time = day0.plusHours(9.0), subject = "数学", plannedTask = "完成一小节错题整理",
                frictionTypes = listOf("任务太大", "害怕落后"), minimumNextStep = "只打开错题本",
                completedMinimumStep = true, note = "$MARKER 示例启动困难记录。"
            ),
            StudyFrictionLog(
                time = day1.plusHours(10.0), subject = "英语", plannedTask = "背 10 个单词",
                frictionTypes = listOf("身体困", "手机分心"), minimumNextStep = "只写下今天要背的 3 个词",
                completedMinimumStep = false, note = "$MARKER 示例启动困难记录。"
            )
        )

        val sleepSessions = listOf(
            SleepSession(
                startTime = day1.plusHours(23.0), endTime = day0.plusHours(7.0),
                sleepType = "夜间睡眠", sleepQuality = 6, wakeEnergy = 5, wakeMood = 6,
                preSleepState = listOf("困倦"), afterWakeState = listOf("清醒"),
                note = "$MARKER 示例夜间睡眠记录。", isSampleData = true
            ),
            SleepSession(
                startTime = day0.plusHours(13.0), endTime = day0.plusHours(13.0).plusMillis(40 * 60_000L),
                sleepType = "午睡", sleepQuality = 6, wakeEnergy = 6, wakeMood = 5,
                preSleepState = listOf("学习后疲劳"), afterWakeState = listOf("清醒"),
                note = "$MARKER 示例午睡记录。", isSampleData = true
            ),
            SleepSession(
                startTime = day1.plusHours(23.0), endTime = day1.plusHours(24.0).plusMillis(90 * 60_000L),
                sleepType = "药后睡眠", sleepQuality = 5, wakeEnergy = 4, wakeMood = 5,
                preSleepState = listOf("药后困"), afterWakeState = listOf("仍然困"),
                relatedMedication = true, note = "$MARKER 示例药后睡眠记录，仅用于演示。", isSampleData = true
            ),
            SleepSession(
                startTime = day2.plusHours(22.0), endTime = day2.plusHours(23.0).plusMillis(20 * 60_000L),
                sleepType = "焦虑后恢复", sleepQuality = 4, wakeEnergy = 3, wakeMood = 4,
                preSleepState = listOf("焦虑"), afterWakeState = listOf("焦虑下降", "头昏"),
                relatedAnxiety = true, note = "$MARKER 示例焦虑后恢复性睡眠记录。", isSampleData = true
            )
        )

        return SampleData(checkIns, episodes, medications, frictions, sleepSessions)
    }

    fun isSample(checkIn: DailyCheckIn) = checkIn.note.contains(MARKER)
    fun isSample(episode: AnxietyEpisode) = episode.note.contains(MARKER)
    fun isSample(medication: MedicationLog) = medication.note.contains(MARKER)
    fun isSample(friction: StudyFrictionLog) = friction.note.contains(MARKER)
    fun isSample(sleep: SleepSession) = sleep.isSampleData == true || sleep.note.contains(MARKER)
}
