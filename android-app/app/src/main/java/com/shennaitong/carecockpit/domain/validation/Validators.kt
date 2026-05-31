package com.shennaitong.carecockpit.domain.validation

import java.time.Instant

// 5 个校验器逐行对应 iOS Services/Validation/*Validator.swift。文案、阈值、error/warning 级别均一致。
// iOS 用纯 enum 静态方法；这里用 object，输入参数与 iOS 完全对齐。

private fun isScore(value: Int): Boolean = value in 0..10

object DailyCheckInValidator {
    fun validate(
        moodScore: Int,
        anxietyScore: Int,
        energyScore: Int,
        sleepHours: Double,
        sleepQuality: Int,
        startupDifficulty: Int,
        note: String
    ): List<ValidationMessage> {
        val messages = mutableListOf<ValidationMessage>()

        if (!isScore(moodScore) || !isScore(anxietyScore) || !isScore(energyScore) ||
            !isScore(sleepQuality) || !isScore(startupDifficulty)
        ) {
            messages.add(ValidationMessage.error("分数要在 0 到 10 之间。"))
        }

        if (sleepHours !in 0.0..24.0) {
            messages.add(ValidationMessage.error("睡眠时长要在 0 到 24 小时之间。"))
        }

        if (note.length > 2_000) {
            messages.add(ValidationMessage.warning("备注有点长，可以先保存，复诊前再精简也来得及。"))
        }

        return messages
    }
}

object AnxietyEpisodeValidator {
    fun validate(
        startTime: Instant,
        endTime: Instant?,
        intensity: Int,
        symptoms: Set<String>,
        triggers: Set<String>,
        copingActions: Set<String>
    ): List<ValidationMessage> {
        val messages = mutableListOf<ValidationMessage>()

        if (intensity !in 0..10) {
            messages.add(ValidationMessage.error("焦虑强度要在 0 到 10 之间。"))
        }

        if (endTime != null && endTime < startTime) {
            messages.add(ValidationMessage.error("结束时间不能比开始时间早。"))
        }

        if (symptoms.isEmpty() && triggers.isEmpty() && copingActions.isEmpty()) {
            messages.add(ValidationMessage.warning("可以先保存，之后也能补充。"))
        }

        return messages
    }
}

object MedicationLogValidator {
    fun validate(
        medicineName: String,
        doseText: String,
        sedationLevel: Int,
        sedationDurationHoursText: String
    ): List<ValidationMessage> {
        val messages = mutableListOf<ValidationMessage>()

        if (medicineName.trim().isEmpty()) {
            messages.add(ValidationMessage.error("请填写药名，或写“按医嘱药物”。"))
        }

        if (doseText.trim().isEmpty()) {
            messages.add(ValidationMessage.error("请填写剂量，或写“按医嘱”。"))
        }

        if (sedationLevel !in 0..10) {
            messages.add(ValidationMessage.error("镇静程度要在 0 到 10 之间。"))
        }

        val trimmedDuration = sedationDurationHoursText.trim()
        if (trimmedDuration.isNotEmpty()) {
            val duration = trimmedDuration.toDoubleOrNull()
            if (duration == null || duration !in 0.0..48.0) {
                messages.add(ValidationMessage.error("镇静持续时间要在 0 到 48 小时之间。"))
                return messages
            }
        }

        return messages
    }
}

object StudyFrictionValidator {
    fun validate(plannedTask: String, minimumNextStep: String): List<ValidationMessage> {
        val messages = mutableListOf<ValidationMessage>()

        if (plannedTask.trim().isEmpty()) {
            messages.add(ValidationMessage.error("可以简单写原计划，例如“数学一小节”。"))
        }

        if (minimumNextStep.trim().isEmpty()) {
            messages.add(ValidationMessage.error("请给自己留一个最小动作，例如“只打开书”。"))
        }

        return messages
    }
}

object SleepSessionValidator {
    fun validate(
        startTime: Instant,
        endTime: Instant?,
        durationMinutes: Int?,
        sleepQuality: Int,
        wakeEnergy: Int,
        wakeMood: Int,
        note: String
    ): List<ValidationMessage> {
        val messages = mutableListOf<ValidationMessage>()

        if (endTime != null && endTime < startTime) {
            messages.add(ValidationMessage.error("结束时间不能比开始时间早。"))
        }

        if (durationMinutes != null) {
            if (durationMinutes <= 0) {
                messages.add(ValidationMessage.error("睡眠时长要大于 0 分钟。"))
            }
            if (durationMinutes > 24 * 60) {
                messages.add(ValidationMessage.error("单次睡眠不建议超过 24 小时。"))
            }
        }

        if (!isScore(sleepQuality) || !isScore(wakeEnergy) || !isScore(wakeMood)) {
            messages.add(ValidationMessage.error("睡眠质量、醒来精力和情绪都要在 0 到 10 之间。"))
        }

        if (note.length > 800) {
            messages.add(ValidationMessage.warning("备注有点长，可以只保留重点，方便复诊时快速看。"))
        }

        return messages
    }
}
