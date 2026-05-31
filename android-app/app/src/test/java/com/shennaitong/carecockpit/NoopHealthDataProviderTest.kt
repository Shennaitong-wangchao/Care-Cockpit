package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.platform.health.HealthAuthStatus
import com.shennaitong.carecockpit.platform.health.HealthDataProvider
import com.shennaitong.carecockpit.platform.health.NoopHealthDataProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// WS-0.3 降级实现单测。验证 NoopHealthDataProvider 在「无健康能力」场景下的契约行为（R12）：
// 不可用、状态 unavailable、请求授权失败、读取返回空列表，且全程不抛异常。
// 纯 JVM 单测（suspend 方法包在 runTest 中），与 iOS NoopHealthDataProvider 测试逐条对齐。
class NoopHealthDataProviderTest {

    private val provider: HealthDataProvider = NoopHealthDataProvider()

    // 降级实现永远报告不可用。
    @Test
    fun testIsAvailableReturnsFalse() {
        assertFalse(provider.isAvailable())
    }

    // 能力缺失 → 授权状态恒为 unavailable。
    @Test
    fun testAuthorizationStatusIsUnavailable() = runTest {
        assertEquals(HealthAuthStatus.unavailable, provider.authorizationStatus())
    }

    // 无可授权对象 → 请求授权恒返回 false。
    @Test
    fun testRequestAuthorizationReturnsFalse() = runTest {
        assertFalse(provider.requestAuthorization())
    }

    // 无数据源 → 读取睡眠样本恒返回空列表，不抛异常。
    @Test
    fun testReadSleepSessionsReturnsEmpty() = runTest {
        val samples = provider.readSleepSessions(since = Instant.ofEpochSecond(1_700_000_000))
        assertTrue(samples.isEmpty())
    }

    // 不同 since 入参都应安全返回空，幂等无副作用。
    @Test
    fun testReadSleepSessionsIsEmptyRegardlessOfSince() = runTest {
        assertTrue(provider.readSleepSessions(since = Instant.EPOCH).isEmpty())
        assertTrue(provider.readSleepSessions(since = Instant.now()).isEmpty())
    }
}
