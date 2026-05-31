package com.shennaitong.carecockpit.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

// 对应 iOS SafetyPlanStore / ReminderSettingsStore（原走 UserDefaults，编码后的 Codable JSON）。
// 这里同样把 DTO 序列化成 JSON 字符串存入 DataStore，key 沿用 iOS 的 v1 命名以便日后迁移对照。
@Singleton
class SafetyPlanStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val key = stringPreferencesKey("careCockpit.safetyPlan.v1")
    private val json = Json { ignoreUnknownKeys = true }

    fun observe(): Flow<SafetyPlanDTO> = dataStore.data.map { prefs ->
        prefs[key]?.let { decode(it) } ?: SafetyPlanDTO()
    }

    suspend fun load(): SafetyPlanDTO {
        val raw = dataStore.data.first()[key] ?: return SafetyPlanDTO()
        return decode(raw)
    }

    suspend fun save(plan: SafetyPlanDTO) {
        val encoded = runCatching { json.encodeToString(SafetyPlanDTO.serializer(), plan) }.getOrNull() ?: return
        dataStore.edit { it[key] = encoded }
    }

    private fun decode(raw: String): SafetyPlanDTO =
        runCatching { json.decodeFromString(SafetyPlanDTO.serializer(), raw) }.getOrDefault(SafetyPlanDTO())
}

@Singleton
class ReminderSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val key = stringPreferencesKey("careCockpit.reminderSettings.v1")
    private val json = Json { ignoreUnknownKeys = true }

    fun observe(): Flow<ReminderSettingsDTO> = dataStore.data.map { prefs ->
        prefs[key]?.let { decode(it) } ?: ReminderSettingsDTO()
    }

    suspend fun load(): ReminderSettingsDTO {
        val raw = dataStore.data.first()[key] ?: return ReminderSettingsDTO()
        return decode(raw)
    }

    suspend fun save(settings: ReminderSettingsDTO) {
        val encoded = runCatching { json.encodeToString(ReminderSettingsDTO.serializer(), settings) }.getOrNull() ?: return
        dataStore.edit { it[key] = encoded }
    }

    private fun decode(raw: String): ReminderSettingsDTO =
        runCatching { json.decodeFromString(ReminderSettingsDTO.serializer(), raw) }.getOrDefault(ReminderSettingsDTO())
}
