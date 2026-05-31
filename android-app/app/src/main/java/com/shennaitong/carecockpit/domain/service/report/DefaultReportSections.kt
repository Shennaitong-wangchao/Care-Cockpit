package com.shennaitong.carecockpit.domain.service.report

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.domain.service.ReportFormatting as F

// AD4 默认复查包的各个「节」。每节逐行对齐原 ReportGenerator 与 iOS，
// 由 ReportPipeline 串联后产出与旧实现逐字节一致的 Markdown（保证老测试通过）。
// 新增 section（如临床摘要结构）只需新增 object 并放进对应管线配置，不改这里。

// 标题节。
object TitleSection : ReportSection {
    override val id = "title"
    override fun render(context: ReportContext): List<String> = listOf("# Care Cockpit 复查包")
}

// 数据范围节：时间窗、生成时间、各类记录条数、安全/隐私声明、脱敏状态。
object DataRangeSection : ReportSection {
    override val id = "data_range"
    override fun render(context: ReportContext): List<String> = with(context) {
        listOf(
            "## 数据范围",
            "- 时间范围：${range.title}（${F.format(F.mediumDateFormatter, start, zone)} - ${F.format(F.mediumDateFormatter, now, zone)}）",
            "- 生成时间：${formatDateTime(now)}",
            "- 数据来源记录数量：今日状态 ${scopedCheckIns.size} 条，焦虑/惊恐发作 $episodeCount 条，用药 $medicationCount 条，学习启动摩擦 ${scopedFrictions.size} 条，睡眠记录 ${scopedSleepSessions.size} 条",
            "- 安全声明：${AppConstants.MEDICAL_BOUNDARY_NOTICE}",
            "- 隐私声明：${AppConstants.PRIVACY_NOTE}",
            "- 脱敏状态：${if (redactionOptions.isRedacted) "部分敏感信息已隐藏" else "未隐藏"}"
        )
    }
}

// 状态概览节：焦虑/用药/睡眠/精力/启动困难的关键数字与 Top 5。
object OverviewSection : ReportSection {
    override val id = "overview"
    override fun render(context: ReportContext): List<String> = with(context) {
        listOf(
            "## 状态概览",
            "- 焦虑发作次数：$episodeCount 次",
            "- 最高焦虑强度：$maxIntensity/10",
            "- 平均焦虑强度：${F.formatNumber(averageIntensity)}/10",
            "- 用药次数：$medicationCount 次",
            "- 平均镇静程度：${F.formatNumber(averageSedation)}/10",
            "- 药后困倦/乏力记录次数：$fatigueRelatedCount 次",
            "- 平均睡眠时长：${F.formatNumber(averageSleep)} 小时",
            "- 平均精力分：${F.formatNumber(averageEnergy)}/10",
            "- 启动困难平均分：${F.formatNumber(averageStartupDifficulty)}/10",
            "- 高频触发因素 Top 5：${F.formatTop(topTriggers)}",
            "- 高频症状 Top 5：${F.formatTop(topSymptoms)}",
            "- 高频启动摩擦 Top 5：${F.formatTop(topFrictions)}"
        )
    }
}

// 睡眠与恢复节。
object SleepRecoverySection : ReportSection {
    override val id = "sleep_recovery"
    override fun render(context: ReportContext): List<String> {
        val lines = mutableListOf("## 睡眠与恢复")
        lines.addAll(body(context))
        return lines
    }

    // 对应 iOS sleepRecoverySection。
    private fun body(context: ReportContext): List<String> {
        val stats = context.sleepStats
        val lines = mutableListOf(
            "- 睡眠记录数量：${stats.sessionCount} 条",
            "- 平均每日睡眠总时长：${F.formatNumber(stats.averageDailyTotalHours)} 小时",
            "- 平均每日白天睡眠时长：${F.formatNumber(stats.averageDailyDaytimeHours)} 小时",
            "- 白天睡眠次数：${stats.daytimeSessionCount} 次",
            "- 药后睡眠次数：${stats.medicationSleepCount} 次",
            "- 焦虑后恢复睡眠次数：${stats.anxietyRecoveryCount} 次",
            "- 平均睡眠质量：${F.formatNumber(stats.averageSleepQuality)}/10",
            "- 平均醒后精力：${F.formatNumber(stats.averageWakeEnergy)}/10",
            "- 常见入睡前状态 Top 5：${F.formatTop(stats.preSleepTop)}",
            "- 常见醒后状态 Top 5：${F.formatTop(stats.afterWakeTop)}",
            "- 睡眠记录只供观察和复诊沟通参考，不是医学判断。"
        )

        if (stats.sessionCount > 0) {
            if (stats.daytimeSessionCount > 0) {
                lines.add("- 白天睡眠主要是补觉、药后睡眠或焦虑后恢复。")
            }
            if (stats.medicationSleepCount > 0) {
                lines.add("- 药后睡眠记录了 ${stats.medicationSleepCount} 次。")
            }
            val stillTiredCount = (stats.afterWakeCounts["仍然困"] ?: 0) + (stats.afterWakeCounts["头昏"] ?: 0)
            if (stillTiredCount > 0) {
                lines.add("- 醒来还觉得困或头昏的情况出现了 $stillTiredCount 次，复诊时可以告诉医生。")
            }
        }
        return lines
    }
}

// 趋势摘要节。
object TrendSummarySection : ReportSection {
    override val id = "trend_summary"
    override fun render(context: ReportContext): List<String> {
        val lines = mutableListOf("## 趋势摘要")
        lines.addAll(body(context))
        return lines
    }

    // 对应 iOS trendSummary。
    private fun body(context: ReportContext): List<String> = with(context) {
        val lines = mutableListOf<String>()

        val highIntensityEpisodes = scopedEpisodes.filter { it.intensity >= 7 }
        if (highIntensityEpisodes.isEmpty()) {
            lines.add("- 这段时间没有记录到 7 分及以上的焦虑发作。")
        } else {
            val periods = F.topItems(highIntensityEpisodes.map { periodLabel(it.startTime) }, 3)
            lines.add("- 焦虑比较高的时候多出现在：${F.formatTop(periods)}。")
        }

        lines.add("- 比较常遇到的触发因素有：${F.formatTop(topTriggers)}。")
        lines.add("- 启动困难时常见的原因有：${F.formatTop(topFrictions)}。")
        lines.add("- 记录了 $fatigueRelatedCount 次用药后困倦或乏力。")

        if (scopedCheckIns.isNotEmpty()) {
            lines.add("- 记录了 ${scopedCheckIns.size} 条状态，方便和医生沟通。")
        }

        if (sleepStats.sessionCount > 0) {
            lines.add("- 记录了 ${sleepStats.sessionCount} 段睡眠，白天小睡 ${sleepStats.daytimeSessionCount} 次。")
            if (sleepStats.medicationSleepCount > 0) {
                lines.add("- 药后睡眠记录了 ${sleepStats.medicationSleepCount} 次。")
            }
            if (sleepStats.anxietyRecoveryCount > 0) {
                lines.add("- 焦虑后恢复睡眠记录了 ${sleepStats.anxietyRecoveryCount} 次。")
            }
            val stillTiredCount = (sleepStats.afterWakeCounts["仍然困"] ?: 0) + (sleepStats.afterWakeCounts["头昏"] ?: 0)
            if (stillTiredCount > 0) {
                lines.add("- 醒来还觉得困或头昏的情况出现了 $stillTiredCount 次，复诊时可以告诉医生。")
            }
        }

        if (scopedMedications.isEmpty()) {
            lines.add("- 这段时间还没有用药记录。")
        }

        if (scopedFrictions.isEmpty()) {
            lines.add("- 这段时间还没有启动困难的记录。")
        }

        lines
    }
}

// 用药记录表节。
object MedicationTableSection : ReportSection {
    override val id = "medication_table"
    override fun render(context: ReportContext): List<String> {
        val lines = mutableListOf(
            "## 用药记录",
            "下面的用药记录只供参考，不能替代医生的建议。",
            "",
            "| 时间 | 药名 | 剂量文本 | 原因 | 镇静程度 | 镇静持续时间 | 副作用 | 备注 |",
            "| --- | --- | --- | --- | --- | --- | --- | --- |"
        )
        lines.addAll(rows(context))
        return lines
    }

    // 对应 iOS medicationRows：按时间倒序取 20 条，逐列脱敏。
    private fun rows(context: ReportContext): List<String> {
        val r = context.redactionOptions
        val rows = context.scopedMedications
            .sortedByDescending { it.time }
            .take(20)
            .map { log ->
                val medicineName = if (r.hidesMedicineName) "药物记录" else F.markdownCellFallback(log.medicineName)
                val dose = if (r.hidesDose) "已隐藏" else F.markdownCellFallback(log.doseText)
                val duration = log.sedationDurationHours?.let { "${F.formatNumber(it)} 小时" } ?: "未记录"
                val note = if (r.hidesDetailedNotes) "已隐藏" else F.markdownCellFallback(log.note)
                "| ${context.formatDateTime(log.time)} | $medicineName | $dose | ${F.markdownCellFallback(log.reason)} | ${log.sedationLevel}/10 | $duration | ${F.formatList(log.sideEffects)} | $note |"
            }
        return if (rows.isEmpty()) listOf("| 暂无记录 | - | - | - | - | - | - | - |") else rows
    }
}

// 焦虑发作时间线节。
object EpisodeTimelineSection : ReportSection {
    override val id = "episode_timeline"
    override fun render(context: ReportContext): List<String> {
        val lines = mutableListOf("## 焦虑发作时间线")
        lines.addAll(body(context))
        return lines
    }

    // 对应 iOS episodeTimeline。
    private fun body(context: ReportContext): List<String> {
        val r = context.redactionOptions
        val lines = context.scopedEpisodes
            .sortedByDescending { it.startTime }
            .take(20)
            .map { episode ->
                val note = if (r.hidesDetailedNotes) "已隐藏" else F.shortFallback(episode.note)
                "- ${context.formatDateTime(episode.startTime)}：强度 ${episode.intensity}/10；症状：${F.formatList(episode.symptoms)}；触发因素：${F.formatList(episode.triggers)}；应对方式：${F.formatList(episode.copingActions)}；是否服药：${if (episode.medicationTaken) "是" else "否"}；备注：$note"
            }
        return if (lines.isEmpty()) listOf("- 暂无记录") else lines
    }
}

// 学习启动摩擦摘要节（含「最近记录摘要」子标题）。
object FrictionSummarySection : ReportSection {
    override val id = "friction_summary"
    override fun render(context: ReportContext): List<String> {
        val lines = mutableListOf(
            "## 学习启动摩擦摘要",
            "- 高频摩擦类型：${F.formatTop(context.topFrictions)}",
            "- 常见最小动作：${F.formatTop(F.topItems(context.scopedFrictions.map { it.minimumNextStep }, 5))}",
            "- 最小动作完成比例：${context.minimumStepCompletionRatio}",
            "- 启动困难是状态信号，不是人格评价。",
            "",
            "### 最近记录摘要"
        )
        lines.addAll(recent(context))
        return lines
    }

    // 对应 iOS recentFrictionSummaries：按时间倒序取 8 条。
    private fun recent(context: ReportContext): List<String> {
        val r = context.redactionOptions
        val lines = context.scopedFrictions
            .sortedByDescending { it.time }
            .take(8)
            .map { log ->
                val note = if (r.hidesDetailedNotes) "已隐藏" else F.shortFallback(log.note)
                "- ${context.formatDateTime(log.time)}：${log.subject ?: "未填科目"}；原计划：${F.markdownCellFallback(log.plannedTask)}；最小动作：${F.markdownCellFallback(log.minimumNextStep)}；完成：${if (log.completedMinimumStep) "是" else "否"}；备注：$note"
            }
        return if (lines.isEmpty()) listOf("- 暂无记录") else lines
    }
}

// 复查问题清单节（报告内嵌版，区别于 C3 交互式问诊清单）。
object DoctorQuestionsSection : ReportSection {
    override val id = "doctor_questions"
    override fun render(context: ReportContext): List<String> {
        val lines = mutableListOf("## 复查问题清单")
        lines.addAll(DoctorQuestionBuilder.questions(context))
        return lines
    }
}

// 安全声明节（管线尾节）。
object SafetyFooterSection : ReportSection {
    override val id = "safety_footer"
    override fun render(context: ReportContext): List<String> = listOf(
        "## 安全声明",
        "- ${AppConstants.MEDICAL_BOUNDARY_NOTICE}",
        "- ${AppConstants.URGENT_HELP_NOTICE}",
        "- 以上内容来自个人记录，仅供复查沟通参考。"
    )
}

// 复查问题清单生成（对应 iOS doctorQuestions）。抽成独立 object 供报告节与 C3 问诊清单服务复用基础问题。
// 文案守 R5/R6：只「可以问问医生……」式转介，不下结论、不连因果。
object DoctorQuestionBuilder {
    fun questions(context: ReportContext): List<String> {
        val questions = mutableListOf(
            "- 可以问问医生：接下来这段时间，哪些状态最值得继续记录？",
            "- 可以问问医生：焦虑或惊恐发作到什么程度，需要马上联系家人或医生？",
            "- 可以问问医生：睡眠、精力和启动困难之间有没有关联，需要继续留意？"
        )

        if (context.medicationCount > 0) {
            questions.add("- 可以问问医生：用药后的困倦、注意力下降或白天状态，还需要重点记录吗？")
            questions.add("- 可以问问医生：目前的用药记录方式，对医生判断够不够用？")
        }

        if (context.fatigueRelatedCount > 0) {
            questions.add("- 可以问问医生：药后困倦/乏力出现了 ${context.fatigueRelatedCount} 次，有没有影响到白天的学习和生活？")
        }

        if (context.sleepStats.sessionCount > 0) {
            questions.add("- 可以问问医生：白天犯困和吃药的时间有没有关系？")
            questions.add("- 可以问问医生：白天补觉比较多，是和睡眠节律、药后反应还是焦虑恢复有关？")
            questions.add("- 可以问问医生：醒来还困、头昏，复诊时需要重点跟医生说吗？")
        }

        if (context.episodeCount > 0) {
            questions.add("- 可以问问医生：最近焦虑/惊恐发作的情况，复诊时需要进一步评估吗？")
        }

        context.topTriggers.firstOrNull()?.let {
            questions.add("- 可以问问医生：「${it.first}」这个触发因素，需不需要记录得更具体一点？")
        }

        context.topFrictions.firstOrNull()?.let {
            questions.add("- 可以问问医生：「${it.first}」这个启动困难，和睡眠、精力或者药后状态有关系吗？")
        }

        questions.add("- 可以问问医生：复诊前如果明显不舒服，应该先联系谁，怎么描述自己的情况？")
        return questions.take(10)
    }
}
