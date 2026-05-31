import Foundation

// MARK: - 语音转写适配器抽象（A3 / 契约 WS-4.2，AD1）
//
// Platform 层适配器：UI/ViewModel 只依赖此 protocol，不直接触碰 Speech 框架。
// 这样能力缺失（设备不支持/未授权）时可注入降级实现（NoopVoiceTranscriber），守 R12；
// 也便于用 fake 注入做单测（R11，见 FakeVoiceTranscriber 注入点）。
//
// 红线落点（R1 设备端优先）：真实实现 SpeechVoiceTranscriber 强制
// requiresOnDeviceRecognition = true，转写绝不走云。本协议不暴露任何「云」开关，
// 从接口层面杜绝误用。

/// 语音转写授权/能力状态（与 HealthAuthStatus 风格对齐）。
enum VoiceAuthStatus: Equatable {
    /// 尚未询问授权。
    case notDetermined
    /// 已授权（语音识别 + 麦克风）。
    case authorized
    /// 用户拒绝授权。
    case denied
    /// 设备/系统不支持设备端语音识别（降级实现或不支持设备端的语言）。
    case unavailable
}

/// 转写过程中的错误（统一归口，便于上层降级到手动输入）。
enum VoiceTranscriptionError: Error, Equatable {
    /// 能力不可用（不支持设备端识别）。
    case unavailable
    /// 未获授权（语音识别或麦克风被拒）。
    case notAuthorized
    /// 录音/识别过程出错。
    case recognitionFailed
    /// 没有识别到任何语音内容。
    case noSpeechDetected
}

/// 语音转写适配器协议。实现方负责与具体平台框架对接，上层只面向此抽象编程。
protocol VoiceTranscribing {
    /// 当前设备/系统是否支持**设备端**语音转写（R1：不支持设备端即视为不可用，不退化到云）。
    func isAvailable() -> Bool

    /// 查询当前授权状态（语音识别 + 麦克风综合）。
    func authorizationStatus() async -> VoiceAuthStatus

    /// 发起授权请求，返回最终是否获得授权。
    func requestAuthorization() async -> Bool

    /// 开始一次设备端录音转写，返回识别出的最终文本。
    /// 不可用/未授权/出错时抛 VoiceTranscriptionError，由上层降级到手动输入（不崩）。
    func startTranscription() async throws -> String

    /// 停止当前录音（用户松开「按住说话」时调用）。无进行中的转写时为 no-op。
    func stopTranscription()
}
