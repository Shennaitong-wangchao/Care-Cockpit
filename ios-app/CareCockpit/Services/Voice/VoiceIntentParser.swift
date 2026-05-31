import Foundation

// MARK: - 语音意图解析（A3 / 契约 WS-4.2）—— 纯逻辑，可单测（R11）
//
// 输入：设备端转写出的中文文本。
// 输出：VoiceDraft（目标记录类型 + 置信度 + 预填字段）。
// 全程无 IO、无平台依赖、无随机性，便于断言（R11）。
//
// 设计原则：
// - 关键词打分而非自然语言理解：每类记录维护一组中文关键词，命中累计得分，最高分胜出。
// - 保守预填：只填解析得相对可靠的字段（强度数字、命中的症状词、药名 hint），
//   其余留空让用户补；transcript 始终塞进 note 作为校对底稿。
// - 不静默：解析只产出「草稿」，落库与否由用户在预览页决定（见 VoiceCaptureViewModel）。
// - 不越医疗边界：不解析、不推断任何诊断或用药增减意图，仅做记录归类与字段预填（R5/R6/R8）。
enum VoiceIntentParser {

    /// 各记录类型的中文触发关键词。命中即给该类型加分。
    /// 词表与各表单的选项口径尽量对齐，降低误判。
    private static let keywords: [VoiceRecordType: [String]] = [
        .anxiety: ["焦虑", "惊恐", "发作", "心慌", "胸闷", "手抖", "害怕", "失控", "呼吸急促", "想哭", "panic"],
        .medication: ["吃药", "服药", "用药", "药", "片", "毫克", "mg", "剂量", "服用"],
        .dailyCheckIn: ["状态", "打卡", "今天", "情绪", "心情", "精力", "睡眠质量"],
        .sleep: ["睡觉", "睡眠", "睡了", "午睡", "补觉", "几点睡", "几点醒", "小时", "入睡"],
        .studyFriction: ["学习", "拖延", "卡住", "启动困难", "看书", "做题", "作业", "任务", "开不了头"]
    ]

    /// anxiety 症状词，命中则预填到 symptoms（与 AnxietyEpisodeFormView.symptomOptions 对齐）。
    private static let symptomKeywords = ["心慌", "胸闷", "手抖", "头晕", "想哭", "害怕", "失控感", "呼吸急促", "胃不舒服"]

    /// 触发「症状词」匹配的别名 → 标准症状词映射（口语→选项）。
    private static let symptomAliases: [String: String] = [
        "失控": "失控感",
        "喘不上气": "呼吸急促",
        "喘不过气": "呼吸急促",
        "胃不舒服": "胃不舒服",
        "反胃": "胃不舒服"
    ]

    /// 解析转写文本，产出未确认的 VoiceDraft。
    /// - Parameter transcript: 设备端转写文本。
    /// - Returns: VoiceDraft（isConfirmed 恒为 false，等用户确认）。
    static func parse(_ transcript: String) -> VoiceDraft {
        let trimmed = transcript.trimmingCharacters(in: .whitespacesAndNewlines)
        let prefillNote = trimmed

        // 空文本 → unknown，置信度 0，让用户手动补。
        guard !trimmed.isEmpty else {
            return VoiceDraft(transcript: trimmed, recordType: .unknown, confidence: 0,
                              prefill: VoicePrefill(note: prefillNote))
        }

        let lower = trimmed.lowercased()

        // 1) 各类型关键词命中计数。
        var scores: [VoiceRecordType: Int] = [:]
        for (type, words) in keywords {
            let hits = words.filter { lower.contains($0.lowercased()) }.count
            if hits > 0 { scores[type] = hits }
        }

        // 2) 选最高分类型；无命中 → unknown。
        guard let best = scores.max(by: { lhs, rhs in
            // 分数相同时按枚举声明顺序稳定排序，保证结果确定（可测）。
            if lhs.value == rhs.value {
                return order(lhs.key) > order(rhs.key)
            }
            return lhs.value < rhs.value
        }) else {
            return VoiceDraft(transcript: trimmed, recordType: .unknown, confidence: 0,
                              prefill: VoicePrefill(note: prefillNote))
        }

        // 3) 置信度：命中数与是否有竞争对手共同决定（0...1）。
        let confidence = confidenceScore(scores: scores, winner: best.key, winnerHits: best.value)

        // 4) 按类型做保守字段预填。
        let prefill = buildPrefill(for: best.key, transcript: trimmed, note: prefillNote)

        return VoiceDraft(transcript: trimmed, recordType: best.key, confidence: confidence, prefill: prefill)
    }

    // MARK: 私有

    /// 枚举声明顺序，用于同分时稳定决断。
    private static func order(_ type: VoiceRecordType) -> Int {
        VoiceRecordType.allCases.firstIndex(of: type) ?? Int.max
    }

    /// 置信度计算：基础 0.4 + 命中数加成，若存在并列最高分则打折（提示用户核对）。
    private static func confidenceScore(scores: [VoiceRecordType: Int], winner: VoiceRecordType, winnerHits: Int) -> Double {
        let maxValue = scores.values.max() ?? 0
        let tiedCount = scores.values.filter { $0 == maxValue }.count
        // 命中越多越自信：1 次 0.55、2 次 0.7、3+ 次 0.85。
        let base: Double
        switch winnerHits {
        case 1: base = 0.55
        case 2: base = 0.7
        default: base = 0.85
        }
        // 多类型并列最高 → 降到低置信度区间，UI 会提醒用户确认类型。
        let penalty = tiedCount > 1 ? 0.25 : 0.0
        return max(0, min(1, base - penalty))
    }

    /// 按记录类型做字段预填。transcript 始终进 note。
    private static func buildPrefill(for type: VoiceRecordType, transcript: String, note: String) -> VoicePrefill {
        switch type {
        case .anxiety:
            return VoicePrefill(
                note: note,
                intensity: extractScore(from: transcript),
                symptoms: extractSymptoms(from: transcript)
            )
        case .dailyCheckIn:
            return VoicePrefill(note: note, intensity: extractScore(from: transcript))
        case .medication:
            return VoicePrefill(note: note, medicineName: extractMedicineName(from: transcript))
        case .sleep, .studyFriction, .unknown:
            return VoicePrefill(note: note)
        }
    }

    /// 从文本抽取 0...10 的评分/强度数字。匹配「强度7」「7分」「打7分」等口语，取首个合法值。
    static func extractScore(from text: String) -> Int? {
        // 提取所有连续数字串，找落在 0...10 的第一个。
        var current = ""
        for ch in text {
            if ch.isNumber {
                current.append(ch)
            } else if !current.isEmpty {
                if let value = Int(current), (0...10).contains(value) {
                    return value
                }
                current = ""
            }
        }
        if !current.isEmpty, let value = Int(current), (0...10).contains(value) {
            return value
        }
        return nil
    }

    /// 抽取命中的标准症状词（去重、保持词表顺序，结果确定可测）。
    static func extractSymptoms(from text: String) -> [String] {
        var found: [String] = []
        for symptom in symptomKeywords where text.contains(symptom) {
            if !found.contains(symptom) { found.append(symptom) }
        }
        for (alias, standard) in symptomAliases where text.contains(alias) {
            if !found.contains(standard) { found.append(standard) }
        }
        // 按标准词表顺序排序，保证确定性。
        return symptomKeywords.filter { found.contains($0) }
    }

    /// 抽取药名 hint：取「吃了/服用了 X」之后、到分隔符前的片段。解析不出返回 nil。
    /// 仅做粗粒度提取，最终以用户在表单确认为准（不静默写入）。
    static func extractMedicineName(from text: String) -> String? {
        let triggers = ["吃了", "服用了", "服了", "吃", "服用"]
        for trigger in triggers {
            guard let range = text.range(of: trigger) else { continue }
            let after = text[range.upperBound...]
            // 截到首个分隔/数字/量词，避免把剂量也吞进药名。
            let stopChars: Set<Character> = ["，", ",", "。", " ", "、", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "片", "毫", "颗", "粒"]
            var name = ""
            for ch in after {
                if stopChars.contains(ch) { break }
                name.append(ch)
            }
            let trimmed = name.trimmingCharacters(in: .whitespaces)
            if !trimmed.isEmpty { return trimmed }
        }
        return nil
    }
}
