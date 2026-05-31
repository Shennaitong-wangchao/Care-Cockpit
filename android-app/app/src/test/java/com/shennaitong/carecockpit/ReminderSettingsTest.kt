package com.shennaitong.carecockpit

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.data.preferences.ReminderSettingsStore
import com.shennaitong.carecockpit.domain.model.ReminderSettingsDTO
import com.shennaitong.carecockpit.reminders.ReminderRequestFactory
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

// 迁移自 iOS CareCockpitTests/ReminderSettingsTests.swift。
// 被测：domain.model.ReminderSettingsDTO（默认值 + 序列化）、
//       reminders.ReminderRequestFactory.requests（开关/时间/星期换算/不重复复查 + contentIsSafe）、
//       data.preferences.ReminderSettingsStore（DataStore 存取，走 Robolectric）。
//
// 说明：iOS 的 testPermissionStatusMapping 验证 UNAuthorizationStatus → 自定义枚举的映射，
//       Android 改用运行时 POST_NOTIFICATIONS 权限，后端无对应的 permissionState API，故无可迁移对象，省略。
//
// 整个类挂 Robolectric 是为了支撑末尾的 DataStore 存取用例；其余纯逻辑用例在 Robolectric 下同样通过。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReminderSettingsTest {

    // 固定时区与时刻，保证时间/星期换算类用例可复现，与被测函数签名 (now, zone) 一致。
    private val utc: ZoneId = ZoneId.of("UTC")
    private val json = Json { ignoreUnknownKeys = true }

    private val dayMillis = 24L * 60 * 60 * 1000
    private val weekMillis = 7L * dayMillis

    // 对应 iOS testReminderSettingsEncodeDecode：编码后再解码，字段值原样还原。
    // iOS 用 JSONEncoder/JSONDecoder，这里用 kotlinx.serialization（DTO 即 @Serializable）。
    @Test
    fun testReminderSettingsEncodeDecode() {
        val settings = ReminderSettingsDTO(
            isDailyCheckInEnabled = true,
            dailyHour = 21,
            dailyMinute = 15
        )

        val data = json.encodeToString(ReminderSettingsDTO.serializer(), settings)
        val decoded = json.decodeFromString(ReminderSettingsDTO.serializer(), data)

        assertEquals(true, decoded.isDailyCheckInEnabled)
        assertEquals(21, decoded.dailyHour)
        assertEquals(15, decoded.dailyMinute)
    }

    // 对应 iOS testDefaultReminderSettingsCreateNoRequests：默认全关，不产生任何提醒。
    @Test
    fun testDefaultReminderSettingsCreateNoRequests() {
        assertEquals(0, ReminderRequestFactory.requests(ReminderSettingsDTO()).size)
    }

    // 对应 iOS testReminderRequestsUseLowPressureCopy：
    // 同时开启日打卡与周回顾时，恰好产生 2 条提醒，文案为低压力措辞，且全部通过安全检查。
    @Test
    fun testReminderRequestsUseLowPressureCopy() {
        val settings = ReminderSettingsDTO(
            isDailyCheckInEnabled = true,
            isWeeklyReviewEnabled = true
        )
        val requests = ReminderRequestFactory.requests(settings)

        assertEquals(2, requests.size)
        assertTrue(requests.any { it.body == "可以轻轻记录一下今天的状态。" })
        assertTrue(requests.any { it.body == "本周回顾可以帮你整理复查材料。" })
        assertTrue(requests.all { ReminderRequestFactory.contentIsSafe(it) })
    }

    // 对应 iOS testDoctorVisitReminderUsesPreparationCopyOnly：
    // 仅开启复查提醒时，唯一一条提醒使用复查准备文案，标识符正确，且不命中任何高风险表达。
    // iOS 用 Date(timeIntervalSince1970: 1_700_000_000)，这里换成等价的 Instant.ofEpochSecond。
    @Test
    fun testDoctorVisitReminderUsesPreparationCopyOnly() {
        val settings = ReminderSettingsDTO(
            isDoctorVisitReminderEnabled = true,
            doctorVisitDate = Instant.ofEpochSecond(1_700_000_000L)
        )

        val request = ReminderRequestFactory.requests(settings).firstOrNull()

        assertEquals(ReminderRequestFactory.DOCTOR_VISIT_ID, request?.identifier)
        assertEquals("复查前可以整理一下最近记录。", request?.body)
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(request?.body ?: ""))
    }

    // 补充用例（iOS 无独立方法，但覆盖 ReminderRequestFactory 的关键行为）：
    // 复查提醒为不重复（repeats=false），触发时刻等于 doctorVisitDate；日/周提醒为重复，周期分别是 1 天 / 7 天。
    @Test
    fun testDoctorVisitReminderDoesNotRepeat() {
        val visit = Instant.ofEpochSecond(1_700_000_000L)
        val request = ReminderRequestFactory.requests(
            ReminderSettingsDTO(isDoctorVisitReminderEnabled = true, doctorVisitDate = visit)
        ).first()

        assertFalse(request.repeats)
        assertNull(request.repeatIntervalMillis)
        assertEquals(visit.toEpochMilli(), request.triggerAtMillis)
    }

    // 补充用例：复查提醒开启但未设置日期时，不应产生提醒（settings.doctorVisitDate == null 分支）。
    @Test
    fun testDoctorVisitReminderWithoutDateProducesNothing() {
        val requests = ReminderRequestFactory.requests(
            ReminderSettingsDTO(isDoctorVisitReminderEnabled = true, doctorVisitDate = null)
        )
        assertTrue(requests.isEmpty())
    }

    // 补充用例：周回顾的星期换算（Apple weekday 1=周日…7=周六 → java.time DayOfWeek）。
    // 固定 now=周三，weeklyWeekday=6（Apple=周五）应调度到本周或下周五，且周期为 7 天。
    @Test
    fun testWeeklyReminderWeekdayConversion() {
        // 2023-11-15 是周三（UTC）。
        val now = LocalDateTime.of(2023, 11, 15, 8, 0).atZone(utc).toInstant()
        val settings = ReminderSettingsDTO(
            isWeeklyReviewEnabled = true,
            weeklyWeekday = 6, // Apple: 6 = 周五
            weeklyHour = 19,
            weeklyMinute = 0
        )

        val request = ReminderRequestFactory.requests(settings, now = now, zone = utc).first()

        assertEquals(ReminderRequestFactory.WEEKLY_ID, request.identifier)
        assertTrue(request.repeats)
        assertEquals(weekMillis, request.repeatIntervalMillis)
        // 触发时刻应落在周五 19:00。
        val triggerLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(request.triggerAtMillis), utc)
        assertEquals(DayOfWeek.FRIDAY, triggerLdt.dayOfWeek)
        assertEquals(19, triggerLdt.hour)
        assertEquals(0, triggerLdt.minute)
    }

    // 补充用例：日提醒为重复，周期为 1 天。
    @Test
    fun testDailyReminderRepeatsDaily() {
        val request = ReminderRequestFactory.requests(
            ReminderSettingsDTO(isDailyCheckInEnabled = true)
        ).first()

        assertEquals(ReminderRequestFactory.DAILY_ID, request.identifier)
        assertTrue(request.repeats)
        assertEquals(dayMillis, request.repeatIntervalMillis)
    }

    // 存取用例（iOS 走 UserDefaults，Android 走 DataStore）：保存后再读取应原样还原。
    // 用 Robolectric 提供的临时目录创建独立的 Preferences DataStore，避免污染。
    @Test
    fun testReminderSettingsStoreSavesAndLoads() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ReminderSettingsStore(newTestDataStore(context, "reminder_save_load"))

        val settings = ReminderSettingsDTO(
            isDailyCheckInEnabled = true,
            dailyHour = 21,
            dailyMinute = 15,
            isWeeklyReviewEnabled = true,
            weeklyWeekday = 6,
            isDoctorVisitReminderEnabled = true,
            doctorVisitDate = Instant.ofEpochSecond(1_700_000_000L)
        )
        store.save(settings)

        val loaded = store.load()
        assertEquals(true, loaded.isDailyCheckInEnabled)
        assertEquals(21, loaded.dailyHour)
        assertEquals(15, loaded.dailyMinute)
        assertEquals(true, loaded.isWeeklyReviewEnabled)
        assertEquals(6, loaded.weeklyWeekday)
        assertEquals(true, loaded.isDoctorVisitReminderEnabled)
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), loaded.doctorVisitDate)
    }

    // 存取用例：空存储读取应返回默认 DTO（全关），与 iOS 默认值一致。
    @Test
    fun testReminderSettingsStoreReturnsDefaultsWhenEmpty() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ReminderSettingsStore(newTestDataStore(context, "reminder_empty"))

        val loaded = store.load()
        assertEquals(ReminderSettingsDTO(), loaded)
        assertFalse(loaded.isDailyCheckInEnabled)
        assertEquals(20, loaded.dailyHour)
        assertEquals(30, loaded.dailyMinute)
        assertNull(loaded.doctorVisitDate)
    }

    // 为每个用例创建独立的 Preferences DataStore，落到 Robolectric 临时目录下的唯一文件。
    private fun newTestDataStore(context: Context, name: String): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { File(context.cacheDir, "datastore/$name.preferences_pb") }
        )
}
