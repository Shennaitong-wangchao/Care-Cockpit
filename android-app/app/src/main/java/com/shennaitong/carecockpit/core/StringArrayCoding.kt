package com.shennaitong.carecockpit.core

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

// 对应 iOS Core/StringArrayCoding.swift。
// SwiftData 不直接存 [String]，iOS 把它编码成 JSON 字符串列存储；Room 这边用同样策略做 TypeConverter，
// 保证备份/导入的字符串数组语义与 iOS 完全一致：空串→空数组，解码失败→空数组（不崩）。
object StringArrayCoding {
    private val json = Json
    private val serializer = ListSerializer(String.serializer())

    fun decode(value: String): List<String> {
        if (value.isEmpty()) return emptyList()
        return try {
            json.decodeFromString(serializer, value)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun encode(values: List<String>): String =
        try {
            json.encodeToString(serializer, values)
        } catch (e: Exception) {
            "[]"
        }
}
