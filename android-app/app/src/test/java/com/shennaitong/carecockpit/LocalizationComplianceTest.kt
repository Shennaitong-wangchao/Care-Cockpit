package com.shennaitong.carecockpit

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.shennaitong.carecockpit.domain.insight.InsightTemplates
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * X5 国际化测试：
 *  1) 关键文案 key 在中英两套资源都存在（缺 key 会编译失败，这里再断言运行期可取到非空值）。
 *  2) 英文医疗/危机/隐私文案过禁词扫描（R6 双语：because/causes/leads to 等英文因果词同样禁）。
 * 用 Robolectric 切换 locale 取英文资源，校验真实编译产物而非源码字符串。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LocalizationComplianceTest {

    private val appContext: Context = ApplicationProvider.getApplicationContext()

    // 切到指定 locale 的 Context，用于取对应语言的 string 资源。
    private fun localizedContext(locale: Locale): Context {
        val config = Configuration(appContext.resources.configuration)
        config.setLocale(locale)
        return appContext.createConfigurationContext(config)
    }

    // 需要双语都存在且非空的关键 key（危机/隐私/洞察/报告/引导核心文案）。
    private val criticalKeys = listOf(
        R.string.crisis_title,
        R.string.crisis_call_emergency,
        R.string.crisis_top_notice,
        R.string.crisis_contact_missing,
        R.string.crisis_safety_plan_empty,
        R.string.crisis_dial_unavailable,
        R.string.onboarding_purpose_message,
        R.string.onboarding_boundary_message,
        R.string.onboarding_privacy_message,
        R.string.onboarding_emergency_message,
        R.string.medical_boundary_notice,
        R.string.urgent_help_notice,
        R.string.privacy_note,
        R.string.insights_intro,
        R.string.insights_talk_to_doctor,
        R.string.report_intro,
        R.string.report_fhir_disclaimer
    )

    @Test
    fun `关键文案中英双语都存在且非空`() {
        val zh = localizedContext(Locale.SIMPLIFIED_CHINESE)
        val en = localizedContext(Locale.ENGLISH)
        for (key in criticalKeys) {
            // %1$s 占位的 crisis_call_emergency 用单参重载安全取值。
            val zhText = if (key == R.string.crisis_call_emergency) zh.getString(key, "120") else zh.getString(key)
            val enText = if (key == R.string.crisis_call_emergency) en.getString(key, "120") else en.getString(key)
            assertTrue("zh 文案为空: ${appContext.resources.getResourceEntryName(key)}", zhText.isNotBlank())
            assertTrue("en 文案为空: ${appContext.resources.getResourceEntryName(key)}", enText.isNotBlank())
        }
    }

    // 英文医疗/危机/隐私文案：逐条过禁词扫描（复用 InsightTemplates 的中英禁词表）。
    @Test
    fun `英文医疗文案不含因果禁词`() {
        val en = localizedContext(Locale.ENGLISH)
        // 取所有需审校的英文文案集中扫描。
        val medicalKeys = criticalKeys + listOf(
            R.string.crisis_emergency_info_empty,
            R.string.report_redaction_on_note,
            R.string.report_redaction_off_note,
            R.string.onboarding_boundary_title
        )
        for (key in medicalKeys) {
            val text = if (key == R.string.crisis_call_emergency) en.getString(key, "120") else en.getString(key)
            assertFalse(
                "英文文案命中因果禁词 (R6): ${appContext.resources.getResourceEntryName(key)} -> $text",
                InsightTemplates.containsBannedPhrase(text)
            )
        }
    }

    // 英文文案不得出现诊断/处方/用药建议式硬措辞（轻量黑名单，复查清单的程序化兜底）。
    @Test
    fun `英文文案不含诊断或用药指令式措辞`() {
        val en = localizedContext(Locale.ENGLISH)
        // 这些是明显越界的英文短语：用药增减指令、诊断断言。措辞要精确，避免误伤正常症状描述
        // （如「if you have trouble breathing」是症状提示，不是诊断，故不拦截宽泛的「you have」）。
        val forbidden = listOf("you should take", "increase your dose", "decrease your dose", "stop taking", "you are diagnosed", "you have a disorder")
        val keys = listOf(
            R.string.medical_boundary_notice,
            R.string.urgent_help_notice,
            R.string.onboarding_boundary_message,
            R.string.crisis_top_notice
        )
        for (key in keys) {
            val text = en.getString(key).lowercase()
            for (phrase in forbidden) {
                assertFalse(
                    "英文文案命中越界措辞: ${appContext.resources.getResourceEntryName(key)} -> '$phrase'",
                    text.contains(phrase)
                )
            }
        }
    }
}
