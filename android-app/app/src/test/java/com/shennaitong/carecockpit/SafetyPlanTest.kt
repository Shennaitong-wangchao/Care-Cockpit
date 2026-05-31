package com.shennaitong.carecockpit

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import com.shennaitong.carecockpit.core.ExportRedactionOptions
import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.data.preferences.SafetyPlanStore
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// 迁移自 iOS CareCockpitTests/SafetyPlanTests.swift。
// 被测：domain.model.SafetyPlanDTO（isEmpty / exportText / 电话脱敏）+ core.SafetyTextPolicy。
// 持久化部分对应 iOS 的 JSONEncoder/Decoder 往返，这里改用 Robolectric DataStore 支撑的 SafetyPlanStore.save/load 验证存取等价。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SafetyPlanTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    // 每个用例新建一份临时文件 DataStore，避免同一文件出现多实例冲突。
    private fun newStore(): SafetyPlanStore {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            context.preferencesDataStoreFile("safety_plan_${System.nanoTime()}")
        }
        return SafetyPlanStore(dataStore)
    }

    @Test
    fun testSafetyPlanStoreSaveLoadRoundTrip() = runTest {
        // 对应 iOS encode/decode 往返：保存后再读回，文本字段应原样保留。
        val store = newStore()
        val plan = SafetyPlanDTO(
            emergencyContactName = "妈妈",
            emergencyContactPhone = "123",
            helpfulCalmingActions = "陪我坐一会"
        )

        store.save(plan)
        val decoded = store.load()

        assertEquals("妈妈", decoded.emergencyContactName)
        assertEquals("123", decoded.emergencyContactPhone)
        assertEquals("陪我坐一会", decoded.helpfulCalmingActions)
    }

    @Test
    fun testSafetyPlanExportIncludesEmergencyContact() {
        // 导出文本应包含紧急联系人姓名、电话与急救边界提示。
        val text = SafetyPlanDTO(emergencyContactName = "妈妈", emergencyContactPhone = "123").exportText()

        assertTrue(text.contains("妈妈"))
        assertTrue(text.contains("123"))
        assertTrue(text.contains("紧急情况请联系家人、医生或急救"))
    }

    @Test
    fun testSafetyPlanRedactionHidesPhone() {
        // 开启电话脱敏后：保留姓名，电话被替换为「已隐藏」。
        val text = SafetyPlanDTO(emergencyContactName = "妈妈", emergencyContactPhone = "123")
            .exportText(redactionOptions = ExportRedactionOptions(hidesEmergencyPhone = true))

        assertTrue(text.contains("妈妈"))
        assertFalse(text.contains("123"))
        assertTrue(text.contains("已隐藏"))
    }

    @Test
    fun testSafetyPlanDoesNotContainDangerousAdvice() {
        // 默认空计划导出文本不得包含危险措辞，且不命中任何禁用表达。
        val text = SafetyPlanDTO().exportText()

        assertFalse(text.contains("自伤方法"))
        assertFalse(text.contains("危险行为"))
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(text))
    }
}
