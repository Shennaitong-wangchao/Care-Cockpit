package com.shennaitong.carecockpit.core

// 对应 iOS Core/SafetyTextPolicy.swift。
// 集中管理禁止出现在自动生成文本中的高风险表达，避免报告/周回顾/通知给出医疗建议口吻。
object SafetyTextPolicy {
    val forbiddenPhrases = listOf(
        "应当加药",
        "应当减药",
        "应当停药",
        "建议服药",
        "诊断为",
        "病情加重",
        "病情好转",
        "你患有",
        "你应该自行调整"
    )

    // 紧邻在违规词前的否定词予以豁免，避免「不建议服药」「无需加药」这类否定表达被误判。
    private val negationPrefixes = listOf("不", "无需", "不要", "未", "别", "勿", "无须")

    fun forbiddenMatches(text: String): List<String> =
        forbiddenPhrases.filter { phrase ->
            occurrences(phrase, text).any { !isNegated(it, text) }
        }

    fun isAllowed(text: String): Boolean = forbiddenMatches(text).isEmpty()

    // 返回 phrase 在 text 中每次出现的起始下标。
    private fun occurrences(phrase: String, text: String): List<Int> {
        val indices = mutableListOf<Int>()
        var searchStart = 0
        while (true) {
            val idx = text.indexOf(phrase, startIndex = searchStart)
            if (idx < 0) break
            indices.add(idx)
            searchStart = idx + phrase.length
        }
        return indices
    }

    // 命中点之前的文本是否以某个否定前缀结尾。
    private fun isNegated(matchStart: Int, text: String): Boolean {
        val prefix = text.substring(0, matchStart)
        return negationPrefixes.any { prefix.endsWith(it) }
    }
}
