package com.shennaitong.carecockpit

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.shennaitong.carecockpit.data.preferences.EntitlementStore
import com.shennaitong.carecockpit.di.EntitlementManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

// 迁移自 iOS CareCockpitTests/EntitlementStoreTests.swift。
// 被测：data.preferences.EntitlementStore（DataStore 实现）与 di.EntitlementManager。
//
// iOS 与 Android 的关键差异（逐条对照时已据此适配）：
//  1. iOS 用 UserDefaults 同步静态方法；Android 改为注入 DataStore<Preferences> 的实例方法，且全部 suspend。
//     因此每条 suspend 测试包在 runTest 中执行。
//  2. iOS 每个测试用全新的 UserDefaults suite 做隔离；这里每个测试用全新的临时
//     DataStore 文件（PreferenceDataStoreFactory.create 指向 tmp 文件）做隔离。
//     DataStore 对同一文件全进程单实例，故每次都用唯一文件名避免冲突。
//  3. iOS installDate 存秒（timeIntervalSince1970）；Android 存毫秒（toEpochMilli）。
//     测试构造时间统一用 Instant.ofEpochSecond(...)（无亚毫秒，毫秒往返不丢精度）。
//  4. iOS EntitlementManager.bootstrap(now:) 可传入固定时间；Android bootstrap() 无参，
//     内部用 Instant.now()。因此「种下首装时间」一条改为断言：bootstrap 前后取窗口，
//     installDate 非空且落在窗口内，行为意图（首装时间被种下 + grandfather 被载入）保持一致。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EntitlementStoreTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    // 为每个 DataStore 生成唯一文件名（DataStore 要求文件后缀为 .preferences_pb）。
    private var fileCounter = 0

    // 新建一个指向全新临时文件的 EntitlementStore，等价于 iOS 的全新 UserDefaults suite。
    private fun newStore(): EntitlementStore {
        val file = File(tmpFolder.root, "entitlement_${fileCounter++}.preferences_pb")
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create { file }
        return EntitlementStore(dataStore)
    }

    // 对应 iOS testInstallDateRecordedOnFirstCall：首次调用写入并返回该时间，installDate 可读回。
    @Test
    fun installDateRecordedOnFirstCall() = runTest {
        val store = newStore()
        assertNull(store.installDate())

        val now = Instant.ofEpochSecond(1_700_000_000)
        val recorded = store.recordInstallDateIfNeeded(now)

        assertEquals(now, recorded)
        assertEquals(now, store.installDate())
    }

    // 对应 iOS testInstallDateNotOverwrittenOnSecondCall：
    // 二次调用必须返回首装日期，不能被覆盖——否则老用户识别失效。
    @Test
    fun installDateNotOverwrittenOnSecondCall() = runTest {
        val store = newStore()
        val first = Instant.ofEpochSecond(1_700_000_000)
        store.recordInstallDateIfNeeded(first)

        val later = Instant.ofEpochSecond(1_800_000_000)
        val returned = store.recordInstallDateIfNeeded(later)

        assertEquals(first, returned)
        // 复核底层确实仍是首装时间，未被覆盖。
        assertEquals(first, store.installDate())
    }

    // 对应 iOS testGrandfatheredRoundTrip：grandfather 标记可读写、可来回切换。
    @Test
    fun grandfatheredRoundTrip() = runTest {
        val store = newStore()
        assertFalse(store.isGrandfathered())

        store.setGrandfathered(true)
        assertTrue(store.isGrandfathered())

        store.setGrandfathered(false)
        assertFalse(store.isGrandfathered())
    }

    // 对应 iOS testMigrationRecoveryRoundTrip：迁移恢复标记与路径可记录、可清除。
    @Test
    fun migrationRecoveryRoundTrip() = runTest {
        val store = newStore()
        assertFalse(store.didRecoverFromMigration())
        assertNull(store.recoveredStorePath())

        store.recordMigrationRecovery(storePath = "/tmp/recovered")
        assertTrue(store.didRecoverFromMigration())
        assertEquals("/tmp/recovered", store.recoveredStorePath())

        store.clearMigrationRecovery()
        assertFalse(store.didRecoverFromMigration())
        assertNull(store.recoveredStorePath())
    }

    // 对应 iOS testAllFeaturesUnlockedThisPhase：
    // 锁定当前契约——本期所有 Feature 必须解锁。接计费时若误改默认值，此测试会失败提醒。
    @Test
    fun allFeaturesUnlockedThisPhase() = runTest {
        val manager = EntitlementManager(newStore())
        val features = listOf(
            EntitlementManager.Feature.ADVANCED_TRENDS,
            EntitlementManager.Feature.DOCTOR_VISIT_PACKET_PDF,
            EntitlementManager.Feature.WEEKLY_REVIEW,
            EntitlementManager.Feature.REMINDERS,
        )
        for (feature in features) {
            assertTrue(manager.isUnlocked(feature))
        }
    }

    // 对应 iOS testBootstrapSeedsInstallDateAndLoadsGrandfather：
    // bootstrap 后应已种下首装时间并载入 grandfather 标记。
    // 适配：Android bootstrap() 无 now 参数，改为断言 installDate 落在 bootstrap 前后窗口内。
    @Test
    fun bootstrapSeedsInstallDateAndLoadsGrandfather() = runTest {
        val store = newStore()
        store.setGrandfathered(true)
        val manager = EntitlementManager(store)

        // EntitlementStore 以毫秒存储；窗口边界同样截断到毫秒，避免纳秒精度导致的边界误判。
        val before = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS)
        manager.bootstrap()
        val after = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS).plusMillis(1)

        val installDate = store.installDate()
        assertNotNull(installDate)
        // 首装时间应在 bootstrap 调用窗口内被种下（[before, after]，含边界）。
        assertTrue(installDate!! >= before && installDate <= after)
        assertTrue(manager.isGrandfathered)
    }
}
