package com.shennaitong.carecockpit.platform.voice

// A3 语音速记的 Platform 适配器抽象（契约 WS-4.2 / AD1）。
// Service/UI 只依赖本接口，真实实现走 Android SpeechRecognizer 离线模型，
// 能力缺失/被拒时注入 NoopVoiceTranscriber 优雅降级（R12）。
// 命名与签名与 iOS VoiceTranscribing 协议逐一对齐（R9）。
//
// 红线：
// - R1 设备端优先：真实实现强制 EXTRA_PREFER_OFFLINE，转写不走云。
// - R12：无 RECORD_AUDIO 权限 / 设备无识别服务 / 不支持离线 → isAvailable=false，
//   start 安全失败回调 Error，绝不崩溃；UI 据此降级到纯手动输入。

// 转写过程中的事件流（回调式，避免上层强依赖协程实现细节，便于双端对齐）。
sealed interface VoiceTranscriptionEvent {
    // 拿到一段（可能是中间态）转写文本。isFinal=true 表示本句最终结果。
    data class Partial(val text: String, val isFinal: Boolean) : VoiceTranscriptionEvent

    // 本次转写正常结束，给出最终文本与置信度（不可得时 confidence 为 null）。
    data class Completed(val text: String, val confidence: Float?) : VoiceTranscriptionEvent

    // 转写失败/被拒/不可用，携带可读原因（仅本地提示，不外传）。UI 据此降级。
    data class Error(val reason: VoiceTranscriptionError) : VoiceTranscriptionEvent
}

// 转写失败原因。与 iOS VoiceTranscriptionError 对齐，UI 按类型给不同引导文案。
enum class VoiceTranscriptionError {
    // 设备/系统不具备语音识别能力（无识别服务）。
    unavailable,
    // 缺少 RECORD_AUDIO 麦克风权限。
    permissionDenied,
    // 设备不支持离线/设备端识别（守 R1，不退化到云端）。
    onDeviceUnsupported,
    // 没听到有效语音（静音/超时）。
    noSpeech,
    // 其它运行时错误。
    failed
}

// 语音转写抽象。所有方法在主线程调用，结果通过 onEvent 回调投递。
interface VoiceTranscriber {
    // 当前设备是否具备「设备端语音识别」能力（含权限可申请、有识别服务）。
    // 仅做能力探测，不触发权限弹窗。false → UI 隐藏/置灰语音入口，降级到手动输入。
    fun isAvailable(): Boolean

    // 开始一次设备端转写（按住说话）。onEvent 投递中间/最终结果或错误。
    // 调用方需已持有 RECORD_AUDIO 权限；未授权时真实实现回调 Error(permissionDenied)，不崩。
    fun start(onEvent: (VoiceTranscriptionEvent) -> Unit)

    // 结束本次转写（松手）。触发最终结果回调后释放识别器资源。
    fun stop()

    // 取消并释放资源（页面退出/降级时调用），不投递 Completed。
    fun cancel()
}
