import Foundation
import SwiftData
import SwiftUI

// MARK: - 语音速记会话 ViewModel（A3 / 契约 WS-4.2）
//
// 串起完整流程：按住说话 → 设备端转写 → 解析意图生成 VoiceDraft → 用户在预览页校对/改类型 →
// 确认才落库（不静默写入）。能力缺失/被拒时进入 .unavailable/.denied 阶段，UI 引导手动输入（R12）。
//
// 转写依赖通过初始化注入，默认降级实现（NoopVoiceTranscriber），便于无能力环境独立运行
// 与 fake 注入单测（R11）。本类不发起任何出站网络请求；转写由注入实现保证设备端（R1）。
@MainActor
@Observable
final class VoiceCaptureViewModel {

    /// 会话阶段，驱动 UI 状态机。
    enum Phase: Equatable {
        /// 待命：可按住说话。
        case idle
        /// 正在录音转写。
        case recording
        /// 转写完成、已生成草稿，进入预览校对。
        case previewing
        /// 能力不可用（设备/语言不支持设备端识别）。
        case unavailable
        /// 授权被拒。
        case denied
    }

    // MARK: 注入依赖

    private let transcriber: VoiceTranscribing

    // MARK: 可观察状态

    /// 当前阶段。
    var phase: Phase = .idle
    /// 当前草稿（previewing 阶段有效，供预览页双向编辑）。
    var draft: VoiceDraft?
    /// 操作结果提示（降级/失败/成功），UI 展示后清除。
    var resultMessage: ResultMessage?

    init(transcriber: VoiceTranscribing = NoopVoiceTranscriber()) {
        self.transcriber = transcriber
    }

    /// 入口能力探测：不可用直接置 unavailable，UI 隐藏/置灰语音入口（R12）。
    var isVoiceAvailable: Bool { transcriber.isAvailable() }

    /// 进入页面时刷新阶段：能力缺失 → unavailable。
    func refreshAvailability() {
        if !transcriber.isAvailable() {
            phase = .unavailable
        }
    }

    /// 用户按下「按住说话」：确保授权 → 开始录音转写。
    /// 任意失败都降级到对应阶段并给提示，绝不崩。
    func startRecording() async {
        guard transcriber.isAvailable() else {
            phase = .unavailable
            resultMessage = ResultMessage(text: "这台设备暂不支持离线语音速记，可以继续手动记录。", kind: .notice)
            return
        }

        // 同意流：未授权先请求；被拒则降级。
        let status = await transcriber.authorizationStatus()
        if status != .authorized {
            let granted = await transcriber.requestAuthorization()
            guard granted else {
                phase = .denied
                resultMessage = ResultMessage(text: "没有麦克风或语音识别权限，可以在系统设置里开启，或继续手动记录。", kind: .notice)
                return
            }
        }

        phase = .recording
        do {
            let text = try await transcriber.startTranscription()
            draft = VoiceIntentParser.parse(text)
            phase = .previewing
        } catch VoiceTranscriptionError.notAuthorized {
            phase = .denied
            resultMessage = ResultMessage(text: "没有麦克风或语音识别权限，可以在系统设置里开启，或继续手动记录。", kind: .notice)
        } catch VoiceTranscriptionError.unavailable {
            phase = .unavailable
            resultMessage = ResultMessage(text: "这台设备暂不支持离线语音速记，可以继续手动记录。", kind: .notice)
        } catch VoiceTranscriptionError.noSpeechDetected {
            phase = .idle
            resultMessage = ResultMessage(text: "没有听清，再试一次，或者手动记录。", kind: .notice)
        } catch {
            phase = .idle
            resultMessage = ResultMessage(text: "语音转写没成功，可以再试一次或手动记录。", kind: .notice)
        }
    }

    /// 用户松手：停止录音，等待识别收尾（结果在 startRecording 的 await 中返回）。
    func stopRecording() {
        guard phase == .recording else { return }
        transcriber.stopTranscription()
    }

    /// 预览页用户改选记录类型（低置信度或解析错时）。
    func updateRecordType(_ type: VoiceRecordType) {
        draft?.recordType = type
    }

    /// 预览页用户确认 → 落库。这是唯一的写库入口，体现「确认才落库」。
    /// - Returns: 是否成功落库。
    @discardableResult
    func confirmAndSave(into context: ModelContext, now: Date = Date()) -> Bool {
        guard var current = draft else { return false }
        guard current.recordType != .unknown else {
            resultMessage = ResultMessage(text: "先选一下这是哪类记录，再保存。", kind: .notice)
            return false
        }

        // 标记已确认，再落库（VoiceDraftComposer 会校验 isConfirmed）。
        current.isConfirmed = true
        draft = current

        let outcome = VoiceDraftComposer.insert(current, into: context, now: now)
        guard case .inserted = outcome else {
            resultMessage = ResultMessage(text: "没能保存这条草稿，请手动补一条。", kind: .error)
            return false
        }

        do {
            try context.saveWithFeedback()
            resultMessage = ResultMessage(text: "已记一笔「\(current.recordType.displayName)」，可以随时去补细节。", kind: .success)
            reset()
            return true
        } catch {
            resultMessage = ResultMessage(text: "保存失败：\(error.localizedDescription)", kind: .error)
            return false
        }
    }

    /// 放弃当前草稿，回到待命（用户取消，不落库）。
    func discardDraft() {
        draft = nil
        if phase == .previewing { phase = .idle }
    }

    /// 重置回干净待命态。
    func reset() {
        draft = nil
        phase = transcriber.isAvailable() ? .idle : .unavailable
    }
}
