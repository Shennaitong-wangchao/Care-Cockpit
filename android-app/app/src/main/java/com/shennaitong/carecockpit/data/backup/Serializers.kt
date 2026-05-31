package com.shennaitong.carecockpit.data.backup

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

// iOS JSONEncoder/Decoder 用 .iso8601 编码 Date。这里对齐 ISO8601（带秒、UTC Z 后缀）。
// 兼容读：能解析带毫秒/带偏移的 ISO8601；写：统一输出 iOS 风格 yyyy-MM-dd'T'HH:mm:ss'Z'。
object InstantIso8601Serializer : KSerializer<Instant> {
    // iOS .iso8601 默认不含小数秒，输出 UTC。
    private val outputFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC)

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(outputFormatter.format(value))
    }

    override fun deserialize(decoder: Decoder): Instant {
        val raw = decoder.decodeString()
        return parse(raw)
    }

    // 宽松解析：先试标准 Instant.parse（带 Z 或小数秒），再退到 OffsetDateTime（带 +08:00 偏移）。
    fun parse(raw: String): Instant =
        runCatching { Instant.parse(raw) }
            .recoverCatching { OffsetDateTime.parse(raw).toInstant() }
            .getOrElse { Instant.parse(raw) }
}

// iOS UUID 在 JSON 里是大写字符串。kotlinx 默认无 UUID 序列化器，这里补上。
object UuidStringSerializer : KSerializer<UUID> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("UUID", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: UUID) {
        encoder.encodeString(value.toString().uppercase())
    }

    override fun deserialize(decoder: Decoder): UUID =
        UUID.fromString(decoder.decodeString())
}
