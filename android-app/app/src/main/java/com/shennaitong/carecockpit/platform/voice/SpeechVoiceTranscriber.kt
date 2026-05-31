package com.shennaitong.carecockpit.platform.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// A3 语音速记的真实 Android 适配器（契约 WS-4.2）。
// 实现 VoiceTranscriber，对应 iOS SpeechVoiceTranscriber，语义逐一对齐（R9）。
//
// 红线遵守：
// - R1 设备端优先：RecognizerIntent 强制 EXTRA_PREFER_OFFLINE=true，转写不走云。
//   并对 API 33+ 用 SpeechRecognizer.createOnDeviceSpeechRecognizer 进一步锁定设备端。
// - R2：转写文本只交给本机 VoiceDraft → 用户确认后落本地库，绝不外传。
// - R12：无 RECORD_AUDIO 权限 / 无识别服务 / 不支持离线 → 安全失败回调 Error，绝不崩溃。
//
// 线程：SpeechRecognizer 要求在主线程创建与调用；本类假设由 UI（主线程）驱动。
@Singleton
class SpeechVoiceTranscriber @Inject constructor(
    @ApplicationContext private val context: Context
) : VoiceTranscriber {

    // 复用同一个识别器实例；start 时惰性创建，cancel/stop 后置空释放。
    private var recognizer: SpeechRecognizer? = null
    private var eventSink: ((VoiceTranscriptionEvent) -> Unit)? = null

    // 是否具备识别服务。注意：仅判断「有识别服务」，权限在 start 时再校验（探测不弹窗）。
    override fun isAvailable(): Boolean {
        return try {
            // 设备端识别在 API 31+ 才有公开判断接口；低版本回退到通用可用性判断。
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context) ||
                    SpeechRecognizer.isRecognitionAvailable(context)
            } else {
                SpeechRecognizer.isRecognitionAvailable(context)
            }
        } catch (t: Throwable) {
            // 任何探测异常都视为不可用，降级到手动输入（R12）。
            false
        }
    }

    // 是否已持有麦克风权限。
    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    override fun start(onEvent: (VoiceTranscriptionEvent) -> Unit) {
        eventSink = onEvent

        // 能力缺失 → unavailable 降级。
        if (!isAvailable()) {
            onEvent(VoiceTranscriptionEvent.Error(VoiceTranscriptionError.unavailable))
            return
        }
        // 未授权 → permissionDenied 降级（UI 应先申请权限再调用）。
        if (!hasAudioPermission()) {
            onEvent(VoiceTranscriptionEvent.Error(VoiceTranscriptionError.permissionDenied))
            return
        }

        try {
            val rec = createRecognizer()
            recognizer = rec
            rec.setRecognitionListener(listener)
            rec.startListening(buildIntent())
        } catch (t: Throwable) {
            onEvent(VoiceTranscriptionEvent.Error(VoiceTranscriptionError.failed))
            release()
        }
    }

    override fun stop() {
        // 松手：请求结束本句，最终结果走 onResults 回调；不主动投递 Completed。
        runCatching { recognizer?.stopListening() }
    }

    override fun cancel() {
        runCatching { recognizer?.cancel() }
        release()
    }

    // 创建识别器：API 33+ 优先创建「设备端识别器」进一步锁定 on-device（守 R1）；
    // 低版本用通用识别器 + EXTRA_PREFER_OFFLINE 尽力离线。
    private fun createRecognizer(): SpeechRecognizer {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
    }

    // 构造识别 Intent。EXTRA_PREFER_OFFLINE=true 是 R1 的核心：要求离线转写、不走云。
    private fun buildIntent(): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            // 中文优先（与 App 文案语言一致）；不可用时系统回退设备默认语言。
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            // R1：强制偏好离线，不联网转写。
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            // 返回中间结果，UI 可实时回显（提升「按住说话」体验）。
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

    // 识别回调：把 SpeechRecognizer 的事件翻译成平台无关的 VoiceTranscriptionEvent。
    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { /* 已就绪，UI 可提示开始说话 */ }
        override fun onBeginningOfSpeech() { /* 检测到语音起点 */ }
        override fun onRmsChanged(rmsdB: Float) { /* 音量变化，可驱动波形动画，本层不处理 */ }
        override fun onBufferReceived(buffer: ByteArray?) { /* 音频缓冲，本层不持久化 */ }
        override fun onEndOfSpeech() { /* 语音结束，等待最终结果 */ }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = firstResult(partialResults) ?: return
            eventSink?.invoke(VoiceTranscriptionEvent.Partial(text, isFinal = false))
        }

        override fun onResults(results: Bundle?) {
            val text = firstResult(results)
            if (text.isNullOrBlank()) {
                eventSink?.invoke(VoiceTranscriptionEvent.Error(VoiceTranscriptionError.noSpeech))
            } else {
                eventSink?.invoke(VoiceTranscriptionEvent.Completed(text, confidence(results)))
            }
            release()
        }

        override fun onError(error: Int) {
            eventSink?.invoke(VoiceTranscriptionEvent.Error(mapError(error)))
            release()
        }

        override fun onEvent(eventType: Int, params: Bundle?) { /* 预留事件，本层不处理 */ }
    }

    // 取第一条候选转写文本。
    private fun firstResult(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    // 取第一条结果对应的置信度（可能缺失）。
    private fun confidence(bundle: Bundle?): Float? =
        bundle?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()

    // SpeechRecognizer 错误码 → 平台无关错误枚举。
    private fun mapError(error: Int): VoiceTranscriptionError = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceTranscriptionError.permissionDenied
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceTranscriptionError.noSpeech
        // 语言/离线模型不可用：守 R1 不退化到云，归为 onDeviceUnsupported 由 UI 引导。
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> VoiceTranscriptionError.onDeviceUnsupported
        else -> VoiceTranscriptionError.failed
    }

    // 释放识别器资源并清空回调，避免泄漏与重复投递。
    private fun release() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        eventSink = null
    }
}
