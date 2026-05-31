package com.shennaitong.carecockpit.platform.voice

import javax.inject.Inject

// 语音转写适配器的降级实现（R12）。
// 当设备无语音识别能力、不支持离线、或作为极端兜底时由 DI 注入本实现：
// 始终不可用，start 立即回调 Error(unavailable)，stop/cancel 无副作用，保证不崩、不空屏。
// 对应 iOS NoopVoiceTranscriber。UI 探测到 isAvailable=false 即降级到纯手动输入。
class NoopVoiceTranscriber @Inject constructor() : VoiceTranscriber {

    // 降级实现永远不可用 → UI 隐藏/置灰语音入口。
    override fun isAvailable(): Boolean = false

    // 无识别能力：立即以 unavailable 失败，不抛异常，便于上层无分支降级。
    override fun start(onEvent: (VoiceTranscriptionEvent) -> Unit) {
        onEvent(VoiceTranscriptionEvent.Error(VoiceTranscriptionError.unavailable))
    }

    // 无会话可结束，空操作。
    override fun stop() { /* no-op */ }

    // 无资源可释放，空操作。
    override fun cancel() { /* no-op */ }
}
