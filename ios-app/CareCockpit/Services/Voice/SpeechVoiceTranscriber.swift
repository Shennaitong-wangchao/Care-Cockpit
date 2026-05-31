import Foundation
import Speech
import AVFoundation

// MARK: - 设备端语音转写真实实现（A3 / 契约 WS-4.2，R1 铁律）
//
// 用 Apple Speech 框架做**设备端**转写：SFSpeechRecognizer + SFSpeechAudioBufferRecognitionRequest，
// 强制 requiresOnDeviceRecognition = true —— 转写绝不走云（R1）。
//
// 降级（R12）：
// - 设备/语言不支持设备端识别 → isAvailable() = false，startTranscription 抛 .unavailable。
// - 授权被拒 → 抛 .notAuthorized。
// - 录音/识别出错 → 抛 .recognitionFailed。
// 上层（VoiceCaptureViewModel）捕获后回退到手动输入，不崩、不空屏。
//
// 注意：本类直接持有音频与识别会话状态，非线程安全，约定只在主 actor 使用。
@MainActor
final class SpeechVoiceTranscriber: VoiceTranscribing {

    private let recognizer: SFSpeechRecognizer?
    private let audioEngine = AVAudioEngine()
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?

    /// 用系统当前区域初始化识别器；可注入指定 locale 便于测试/多语言。
    init(locale: Locale = Locale.current) {
        self.recognizer = SFSpeechRecognizer(locale: locale)
    }

    /// 设备端可用的判定：识别器存在 + 可用 + **支持设备端识别**。
    /// supportsOnDeviceRecognition 为 false 时直接判不可用，绝不退化到云（R1）。
    func isAvailable() -> Bool {
        guard let recognizer else { return false }
        return recognizer.isAvailable && recognizer.supportsOnDeviceRecognition
    }

    /// 综合语音识别 + 麦克风两项授权状态。任一被拒即 denied；其一未决即 notDetermined。
    func authorizationStatus() async -> VoiceAuthStatus {
        guard isAvailable() else { return .unavailable }

        let speechStatus = SFSpeechRecognizer.authorizationStatus()
        let micStatus = AVAudioApplication.shared.recordPermission

        switch speechStatus {
        case .denied, .restricted:
            return .denied
        case .notDetermined:
            return .notDetermined
        case .authorized:
            switch micStatus {
            case .denied: return .denied
            case .undetermined: return .notDetermined
            case .granted: return .authorized
            @unknown default: return .notDetermined
            }
        @unknown default:
            return .notDetermined
        }
    }

    /// 依次请求语音识别与麦克风授权，全部通过才返回 true。
    func requestAuthorization() async -> Bool {
        guard isAvailable() else { return false }

        let speechGranted = await withCheckedContinuation { (continuation: CheckedContinuation<Bool, Never>) in
            SFSpeechRecognizer.requestAuthorization { status in
                continuation.resume(returning: status == .authorized)
            }
        }
        guard speechGranted else { return false }

        let micGranted = await withCheckedContinuation { (continuation: CheckedContinuation<Bool, Never>) in
            AVAudioApplication.requestRecordPermission { granted in
                continuation.resume(returning: granted)
            }
        }
        return micGranted
    }

    /// 开始设备端录音转写。返回识别到的最终文本。
    /// 流程：校验能力/授权 → 配置音频会话 → 装 on-device 请求 → 启动 tap 喂音频 →
    /// 识别任务回调 isFinal 时返回文本。任何环节失败抛 VoiceTranscriptionError。
    func startTranscription() async throws -> String {
        guard isAvailable(), let recognizer else {
            throw VoiceTranscriptionError.unavailable
        }
        guard await authorizationStatus() == .authorized else {
            throw VoiceTranscriptionError.notAuthorized
        }

        // 清理可能残留的上一次会话。
        resetSession()

        let request = SFSpeechAudioBufferRecognitionRequest()
        // R1 铁律：强制设备端识别，绝不走云。
        request.requiresOnDeviceRecognition = true
        request.shouldReportPartialResults = false
        self.request = request

        // 配置音频会话用于录音。
        let audioSession = AVAudioSession.sharedInstance()
        do {
            try audioSession.setCategory(.record, mode: .measurement, options: .duckOthers)
            try audioSession.setActive(true, options: .notifyOthersOnDeactivation)
        } catch {
            resetSession()
            throw VoiceTranscriptionError.recognitionFailed
        }

        // 安装 tap，把麦克风缓冲喂给识别请求。
        let inputNode = audioEngine.inputNode
        let format = inputNode.outputFormat(forBus: 0)
        inputNode.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak request] buffer, _ in
            request?.append(buffer)
        }

        audioEngine.prepare()
        do {
            try audioEngine.start()
        } catch {
            resetSession()
            throw VoiceTranscriptionError.recognitionFailed
        }

        // 用 continuation 把基于回调的识别任务桥接成 async/await。
        return try await withCheckedThrowingContinuation { continuation in
            // resumeOnce 保证 continuation 只被消费一次，避免重复 resume 崩溃。
            var hasResumed = false
            func resumeOnce(_ result: Result<String, Error>) {
                guard !hasResumed else { return }
                hasResumed = true
                // 识别任务回调可能在非主线程触发，而 resetSession 是 @MainActor 隔离的；
                // 跳回主 actor 做清理，避免跨 actor 同步调用（Swift 并发安全）。
                Task { @MainActor in self.resetSession() }
                continuation.resume(with: result)
            }

            self.task = recognizer.recognitionTask(with: request) { result, error in
                if let result, result.isFinal {
                    let text = result.bestTranscription.formattedString
                        .trimmingCharacters(in: .whitespacesAndNewlines)
                    if text.isEmpty {
                        resumeOnce(.failure(VoiceTranscriptionError.noSpeechDetected))
                    } else {
                        resumeOnce(.success(text))
                    }
                } else if error != nil {
                    resumeOnce(.failure(VoiceTranscriptionError.recognitionFailed))
                }
            }
        }
    }

    /// 用户松手时调用：结束音频输入，触发识别任务收尾给出 isFinal 结果。
    func stopTranscription() {
        request?.endAudio()
        audioEngine.stop()
        audioEngine.inputNode.removeTap(onBus: 0)
    }

    // MARK: 私有

    /// 拆除音频与识别会话，回到干净状态（幂等）。
    private func resetSession() {
        if audioEngine.isRunning {
            audioEngine.stop()
        }
        audioEngine.inputNode.removeTap(onBus: 0)
        request?.endAudio()
        request = nil
        task?.cancel()
        task = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}
