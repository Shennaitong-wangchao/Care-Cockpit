package com.shennaitong.carecockpit.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.shennaitong.carecockpit.data.backup.InstantIso8601Serializer
import com.shennaitong.carecockpit.data.backup.UuidStringSerializer
import com.shennaitong.carecockpit.domain.model.RecordTemplate
import com.shennaitong.carecockpit.domain.model.RecordTemplateKind
import com.shennaitong.carecockpit.domain.model.RecordTemplatePayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

// A8 模板本地存储（契约 WS-4.5「可不进备份首版」）。沿用 SafetyPlanStore/ReminderSettingsStore 的
// 「DTO 序列化成 JSON 串存 DataStore」范式。key 用 v1 命名便于日后迁移对照。
// iOS 用 SwiftData @Model 存 RecordTemplate；Android 这里用 DataStore（不进 Room，不进备份）。
@Singleton
class RecordTemplateStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val key = stringPreferencesKey("careCockpit.recordTemplates.v1")
    // ignoreUnknownKeys：将来给模板加字段时旧数据仍可解。
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(TemplateDto.serializer())

    fun observe(): Flow<List<RecordTemplate>> = dataStore.data.map { prefs ->
        prefs[key]?.let { decode(it) } ?: emptyList()
    }

    // 按类型筛选并按 sortOrder 升序、再按 createdAt 升序（确定性顺序）。
    fun observe(kind: RecordTemplateKind): Flow<List<RecordTemplate>> =
        observe().map { all -> all.filter { it.kind == kind }.sortedWith(displayOrder) }

    suspend fun load(): List<RecordTemplate> {
        val raw = dataStore.data.first()[key] ?: return emptyList()
        return decode(raw)
    }

    // upsert：按 id 覆盖既有项，否则追加。整列表写回（模板数量很小，整存可接受）。
    suspend fun upsert(template: RecordTemplate) {
        val current = load()
        val replaced = current.any { it.id == template.id }
        val updated = if (replaced) {
            current.map { if (it.id == template.id) template else it }
        } else {
            current + template
        }
        persist(updated)
    }

    suspend fun delete(id: UUID) {
        persist(load().filterNot { it.id == id })
    }

    private suspend fun persist(templates: List<RecordTemplate>) {
        val dtos = templates.map { it.toDto() }
        val encoded = runCatching { json.encodeToString(serializer, dtos) }.getOrNull() ?: return
        dataStore.edit { it[key] = encoded }
    }

    // 解码失败回退空列表；单条脏数据（kind/payload 无法解）走 decode 兜底，不整体崩（R12）。
    private fun decode(raw: String): List<RecordTemplate> =
        runCatching { json.decodeFromString(serializer, raw).map { it.toDomain() } }
            .getOrDefault(emptyList())

    // 存储 DTO：UUID/Instant 走与备份一致的序列化器（大写 UUID、ISO8601），kind 存原始字符串。
    @Serializable
    private data class TemplateDto(
        @Serializable(with = UuidStringSerializer::class)
        val id: UUID,
        val name: String,
        val kind: String,
        val payload: RecordTemplatePayload,
        val sortOrder: Int = 0,
        @Serializable(with = InstantIso8601Serializer::class)
        val createdAt: Instant,
        @Serializable(with = InstantIso8601Serializer::class)
        val updatedAt: Instant? = null
    )

    private fun RecordTemplate.toDto() = TemplateDto(
        id = id,
        name = name,
        kind = kind.rawValue,
        payload = payload,
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun TemplateDto.toDomain() = RecordTemplate(
        id = id,
        name = name,
        kind = RecordTemplateKind.decode(kind),
        payload = payload,
        sortOrder = sortOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        private val displayOrder = compareBy<RecordTemplate>({ it.sortOrder }, { it.createdAt })
    }
}
