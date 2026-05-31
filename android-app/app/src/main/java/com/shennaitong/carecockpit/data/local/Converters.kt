package com.shennaitong.carecockpit.data.local

import androidx.room.TypeConverter
import com.shennaitong.carecockpit.core.StringArrayCoding
import java.time.Instant
import java.util.UUID

// Room TypeConverter 集中地。把 Swift 的 Date/UUID/[String] 映射到可存储的基础类型。
class Converters {

    // Swift Date → epoch 毫秒。可空对应 Swift 的可选 Date?。
    @TypeConverter
    fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun longToInstant(value: Long?): Instant? = value?.let { Instant.ofEpochMilli(it) }

    // Swift UUID → 字符串主键。
    @TypeConverter
    fun uuidToString(value: UUID?): String? = value?.toString()

    @TypeConverter
    fun stringToUuid(value: String?): UUID? = value?.let { UUID.fromString(it) }

    // Swift [String]（SwiftData 内部存 JSON 串）→ JSON 串，与 iOS StringArrayCoding 语义一致。
    @TypeConverter
    fun stringListToJson(value: List<String>?): String =
        StringArrayCoding.encode(value ?: emptyList())

    @TypeConverter
    fun jsonToStringList(value: String?): List<String> =
        if (value == null) emptyList() else StringArrayCoding.decode(value)
}
