package com.shennaitong.carecockpit.domain.smartdefaults

import com.shennaitong.carecockpit.domain.model.AnxietyEpisode
import com.shennaitong.carecockpit.domain.model.DailyCheckIn
import com.shennaitong.carecockpit.domain.model.MedicationLog
import com.shennaitong.carecockpit.domain.model.SleepSession
import com.shennaitong.carecockpit.domain.model.StudyFrictionLog
import com.shennaitong.carecockpit.domain.validation.AnxietyEpisodeValidator
import com.shennaitong.carecockpit.domain.validation.DailyCheckInValidator
import com.shennaitong.carecockpit.domain.validation.MedicationLogValidator
import com.shennaitong.carecockpit.domain.validation.SleepSessionValidator
import com.shennaitong.carecockpit.domain.validation.StudyFrictionValidator
import com.shennaitong.carecockpit.domain.validation.hasErrors
import java.time.Instant

// A7 事后补录与时间回溯（契约 WS-4.5）。难受时「只点一下」就落一笔最小合法记录，事后用现有表单二次编辑补细节。
// 逐函数对齐 iOS Services/QuickRecord/QuickRecordService.swift（R9）。
// 设计：
//   ① 工厂函数纯构造最小记录对象（无 IO），保证只填必填项即合法——可单测「最小记录合法性」。
//   ② 落库由调用方（ViewModel）走 repository.upsert，失败交调用方处理（不静默吞错）。
//   ③ 最小记录内容刻意保守、可识别（如「按医嘱药物」），方便用户事后认出并补全。
// 合法性以各 Validator 为准：本服务的工厂值必须让对应 Validator 返回无 error。
object QuickRecordService {

    // ---- 最小记录工厂（纯构造，不落库）----

    // 焦虑发作最小记录：仅记此刻时间与中性强度，症状/触发/缓解全空，事后补。
    fun makeMinimalAnxietyEpisode(now: Instant = Instant.now()): AnxietyEpisode =
        AnxietyEpisode(startTime = now, intensity = 5, createdAt = now, updatedAt = now)

    // 用药最小记录：药名/剂量用可识别占位，满足「非空」必填，事后改成真实药名剂量。
    fun makeMinimalMedicationLog(now: Instant = Instant.now()): MedicationLog =
        MedicationLog(
            time = now,
            medicineName = "按医嘱药物",
            doseText = "按医嘱",
            reason = "医生安排",
            createdAt = now,
            updatedAt = now
        )

    // 每日状态最小记录：全用中性默认分数，直接合法。
    fun makeMinimalDailyCheckIn(now: Instant = Instant.now()): DailyCheckIn =
        DailyCheckIn(date = now, createdAt = now, updatedAt = now)

    // 睡眠最小记录：仅记开始时间，不填结束/时长（无时长即不触发时长校验），事后补。
    fun makeMinimalSleepSession(now: Instant = Instant.now()): SleepSession =
        SleepSession(startTime = now, endTime = null, durationMinutes = null, createdAt = now, updatedAt = now)

    // 启动困难最小记录：计划与最小动作用占位/默认值，满足必填，事后补。
    fun makeMinimalStudyFrictionLog(now: Instant = Instant.now()): StudyFrictionLog =
        StudyFrictionLog(
            time = now,
            plannedTask = "未填写",
            minimumNextStep = "只打开书",
            createdAt = now,
            updatedAt = now
        )

    // ---- 合法性自检（纯函数，供单测断言最小记录都过各自 Validator；逐项对齐 iOS minimalRecordsAreValid）----
    fun minimalRecordsAreValid(): Boolean {
        val anxiety = AnxietyEpisodeValidator.validate(
            startTime = makeMinimalAnxietyEpisode().startTime,
            endTime = null,
            intensity = makeMinimalAnxietyEpisode().intensity,
            symptoms = emptySet(),
            triggers = emptySet(),
            copingActions = emptySet()
        )
        val med = MedicationLogValidator.validate(
            medicineName = makeMinimalMedicationLog().medicineName,
            doseText = makeMinimalMedicationLog().doseText,
            sedationLevel = makeMinimalMedicationLog().sedationLevel,
            sedationDurationHoursText = ""
        )
        val checkIn = DailyCheckInValidator.validate(
            moodScore = 5, anxietyScore = 5, energyScore = 5,
            sleepHours = 7.0, sleepQuality = 5, startupDifficulty = 5, note = ""
        )
        val sleep = SleepSessionValidator.validate(
            startTime = makeMinimalSleepSession().startTime,
            endTime = null, durationMinutes = null,
            sleepQuality = 5, wakeEnergy = 5, wakeMood = 5, note = ""
        )
        val study = StudyFrictionValidator.validate(
            plannedTask = makeMinimalStudyFrictionLog().plannedTask,
            minimumNextStep = makeMinimalStudyFrictionLog().minimumNextStep
        )
        return !listOf(anxiety, med, checkIn, sleep, study).any { it.hasErrors }
    }
}
