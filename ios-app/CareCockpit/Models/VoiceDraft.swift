import Foundation

// MARK: - 语音速记草稿模型（A3 / 契约 WS-4.2）
//
// VoiceDraft 是设备端转写后的「临时草稿」，**不进备份**（契约 §4.2：可不进备份）。
// 它只在「按住说话 → 转写 → 预览 → 用户确认」这一会话内存活，确认后才由
// VoiceDraftComposer 转成正式 @Model 落库。未确认的草稿随 ViewModel 释放即丢弃。
//
// 红线落点：
// - R1：transcript 来自设备端转写，不走云（见 SpeechVoiceTranscriber）。
// - 不静默写入：isConfirmed 默认 false，只有用户在预览页确认后才置 true 并落库。
// - 纯值类型、无平台依赖：解析逻辑（VoiceIntentParser）可单测。

/// 语音草稿要落成哪一类记录。与五类记录一一对应，外加 unknown 兜底。
enum VoiceRecordType: String, CaseIterable, Identifiable, Equatable {
    /// 焦虑/惊恐发作记录。
    case anxiety
    /// 用药记录。
    case medication
    /// 每日状态打卡。
    case dailyCheckIn
    /// 睡眠记录。
    case sleep
    /// 启动困难记录。
    case studyFriction
    /// 无法判断记录类型（降级：让用户在预览页手动选）。
    case unknown

    var id: String { rawValue }

    /// 中文展示名（用于草稿预览页）。
    var displayName: String {
        switch self {
        case .anxiety: return "焦虑/惊恐发作"
        case .medication: return "用药记录"
        case .dailyCheckIn: return "每日状态"
        case .sleep: return "睡眠记录"
        case .studyFriction: return "启动困难"
        case .unknown: return "未识别类型"
        }
    }

    /// SF Symbol 图标，与 RecordsHomeView 口径对齐。
    var systemImage: String {
        switch self {
        case .anxiety: return "waveform.path.ecg"
        case .medication: return "pills"
        case .dailyCheckIn: return "calendar"
        case .sleep: return "moon.zzz"
        case .studyFriction: return "rectangle.and.pencil.and.ellipsis"
        case .unknown: return "questionmark.circle"
        }
    }

    /// 可由用户在预览页选择的具体类型（排除 unknown 兜底项）。
    static var selectableCases: [VoiceRecordType] {
        allCases.filter { $0 != .unknown }
    }
}

/// 从转写文本解析出的预填字段。各字段都是「可选 hint」，缺失即留空让用户补。
/// 只放跨记录通用、解析得相对可靠的字段，避免过度猜测污染用户数据。
struct VoicePrefill: Equatable {
    /// 备注：默认整段转写文本，作为用户校对底稿。
    var note: String
    /// 强度/评分（0...10），用于 anxiety.intensity 或 dailyCheckIn 的分值。
    var intensity: Int?
    /// 命中的症状关键词（anxiety 专用），与表单选项口径一致。
    var symptoms: [String]
    /// 药名 hint（medication 专用），解析不出则为 nil。
    var medicineName: String?

    init(note: String = "", intensity: Int? = nil, symptoms: [String] = [], medicineName: String? = nil) {
        self.note = note
        self.intensity = intensity
        self.symptoms = symptoms
        self.medicineName = medicineName
    }
}

/// 语音速记草稿。转写文本 + 目标记录类型 + 置信度 + 是否已确认 + 预填字段。
struct VoiceDraft: Equatable {
    /// 设备端转写出的原始文本。
    var transcript: String
    /// 解析出的目标记录类型。
    var recordType: VoiceRecordType
    /// 类型识别置信度（0...1）。低置信度时 UI 提示用户确认类型。
    var confidence: Double
    /// 用户是否已在预览页确认。默认 false——**未确认绝不落库**。
    var isConfirmed: Bool
    /// 预填字段。
    var prefill: VoicePrefill

    init(
        transcript: String,
        recordType: VoiceRecordType = .unknown,
        confidence: Double = 0,
        isConfirmed: Bool = false,
        prefill: VoicePrefill = VoicePrefill()
    ) {
        self.transcript = transcript
        self.recordType = recordType
        self.confidence = confidence
        self.isConfirmed = isConfirmed
        self.prefill = prefill
    }

    /// 置信度是否偏低（< 0.5）。UI 据此提醒用户「不太确定，请核对类型」。
    var isLowConfidence: Bool { confidence < 0.5 }
}
