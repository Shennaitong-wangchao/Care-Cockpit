package com.shennaitong.carecockpit.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

// 对应 iOS Services/Entitlement/EntitlementStore.swift。
// iOS 走 UserDefaults；Android 用 DataStore。记录首装时间、grandfather 状态、迁移恢复信息。
// 注意：DataStore 全异步，对应 iOS 同步 API 的地方改为 suspend。
@Singleton
class EntitlementStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val installDate = longPreferencesKey("careCockpit.installDate.v1")
        val grandfathered = booleanPreferencesKey("careCockpit.grandfathered.v1")
        val migrationRecovered = booleanPreferencesKey("careCockpit.migrationRecovered.v1")
        val recoveredStorePath = stringPreferencesKey("careCockpit.recoveredStorePath.v1")
    }

    // 已存在则不覆盖，首次写入并返回。用于识别「商业化上线前安装」的老用户。
    suspend fun recordInstallDateIfNeeded(now: Instant = Instant.now()): Instant {
        val existing = installDate()
        if (existing != null) return existing
        dataStore.edit { it[Keys.installDate] = now.toEpochMilli() }
        return now
    }

    suspend fun installDate(): Instant? {
        val millis = dataStore.data.first()[Keys.installDate] ?: return null
        return Instant.ofEpochMilli(millis)
    }

    suspend fun isGrandfathered(): Boolean =
        dataStore.data.first()[Keys.grandfathered] ?: false

    suspend fun setGrandfathered(value: Boolean) {
        dataStore.edit { it[Keys.grandfathered] = value }
    }

    suspend fun recordMigrationRecovery(storePath: String?) {
        dataStore.edit {
            it[Keys.migrationRecovered] = true
            if (storePath != null) it[Keys.recoveredStorePath] = storePath
        }
    }

    suspend fun didRecoverFromMigration(): Boolean =
        dataStore.data.first()[Keys.migrationRecovered] ?: false

    suspend fun recoveredStorePath(): String? =
        dataStore.data.first()[Keys.recoveredStorePath]

    suspend fun clearMigrationRecovery() {
        dataStore.edit {
            it.remove(Keys.migrationRecovered)
            it.remove(Keys.recoveredStorePath)
        }
    }
}
