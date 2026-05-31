import Foundation

// 复查问题清单生成（C1 section + C3 问诊清单共享的模板化问题源）。
// 全部为「转介语言」：把近期记录的事实摆给医生看，问「需不需要…」，绝不下诊断或给用药增减建议（守 R5/R6）。
// 与重构前 ReportGenerator.doctorQuestions 输出逐字一致，保证既有测试不破。
enum ReportDoctorQuestions {
    static func questions(for data: ReportData) -> [String] {
        items(
            episodeCount: data.episodeCount,
            medicationCount: data.medicationCount,
            fatigueRelatedCount: data.fatigueRelatedCount,
            topTriggers: data.topTriggers,
            topFrictions: data.topFrictions,
            sleepStats: data.sleepStats
        )
    }

    static func items(
        episodeCount: Int,
        medicationCount: Int,
        fatigueRelatedCount: Int,
        topTriggers: [(String, Int)],
        topFrictions: [(String, Int)],
        sleepStats: SleepReportSummary
    ) -> [String] {
        var questions: [String] = [
            "- 可以问问医生：接下来这段时间，哪些状态最值得继续记录？",
            "- 可以问问医生：焦虑或惊恐发作到什么程度，需要马上联系家人或医生？",
            "- 可以问问医生：睡眠、精力和启动困难之间有没有关联，需要继续留意？"
        ]

        if medicationCount > 0 {
            questions.append("- 可以问问医生：用药后的困倦、注意力下降或白天状态，还需要重点记录吗？")
            questions.append("- 可以问问医生：目前的用药记录方式，对医生判断够不够用？")
        }

        if fatigueRelatedCount > 0 {
            questions.append("- 可以问问医生：药后困倦/乏力出现了 \(fatigueRelatedCount) 次，有没有影响到白天的学习和生活？")
        }

        if sleepStats.sessionCount > 0 {
            questions.append("- 可以问问医生：白天犯困和吃药的时间有没有关系？")
            questions.append("- 可以问问医生：白天补觉比较多，是和睡眠节律、药后反应还是焦虑恢复有关？")
            questions.append("- 可以问问医生：醒来还困、头昏，复诊时需要重点跟医生说吗？")
        }

        if episodeCount > 0 {
            questions.append("- 可以问问医生：最近焦虑/惊恐发作的情况，复诊时需要进一步评估吗？")
        }

        if let topTrigger = topTriggers.first {
            questions.append("- 可以问问医生：「\(topTrigger.0)」这个触发因素，需不需要记录得更具体一点？")
        }

        if let topFriction = topFrictions.first {
            questions.append("- 可以问问医生：「\(topFriction.0)」这个启动困难，和睡眠、精力或者药后状态有关系吗？")
        }

        questions.append("- 可以问问医生：复诊前如果明显不舒服，应该先联系谁，怎么描述自己的情况？")
        return Array(questions.prefix(10))
    }
}
