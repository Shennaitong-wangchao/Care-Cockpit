import Foundation

// MARK: - 语音转写降级实现（A3 / R12）
//
// 当设备不支持设备端语音识别、用户拒绝授权，或处于无 Speech 框架的运行环境（如单测、
// 预览）时，注入此 Noop 实现作为默认依赖：始终表现为「不可用」，转写抛 .unavailable，
// 让上层无缝回退到手动输入，保证不崩、不空屏（守 R12）。

struct NoopVoiceTranscriber: VoiceTranscribing {
    init() {}

    /// 降级实现永远不可用。
    func isAvailable() -> Bool { false }

    /// 不可用时授权状态恒为 unavailable。
    func authorizationStatus() async -> VoiceAuthStatus { .unavailable }

    /// 不可用时无法授权，恒返回 false。
    func requestAuthorization() async -> Bool { false }

    /// 不可用时无法转写，抛 .unavailable 让上层降级到手动输入。
    func startTranscription() async throws -> String {
        throw VoiceTranscriptionError.unavailable
    }

    /// 无进行中的转写，no-op。
    func stopTranscription() {}
}
