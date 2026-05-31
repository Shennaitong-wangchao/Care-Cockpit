package com.shennaitong.carecockpit

import com.shennaitong.carecockpit.core.AppConstants
import com.shennaitong.carecockpit.core.SafetyTextPolicy
import com.shennaitong.carecockpit.domain.model.SafetyPlanDTO
import com.shennaitong.carecockpit.domain.service.CrisisDialService
import com.shennaitong.carecockpit.domain.service.SafetyCardMigration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

// Wave 3 危机时刻（D1/D3/D4/D5/D6）单测。
// 被测纯逻辑：CrisisDialService（快拨号码清洗/降级）、SafetyCardMigration（旧计划→多卡）、
// 以及危机相关文案的合规性（守 R5/R6/R7）。与 iOS CrisisDialServiceTests 对拍。
class CrisisServiceTest {

    // ---- D3 CrisisDialService：号码清洗 ----

    @Test
    fun testSanitizedPhoneKeepsDigitsAndLeadingPlus() {
        // 保留数字与开头 +，去掉空格/连字符/括号。
        assertEquals("+8613800138000", CrisisDialService.sanitizedPhone("+86 138-0013-8000"))
        assertEquals("01012345678", CrisisDialService.sanitizedPhone("(010) 1234 5678"))
    }

    @Test
    fun testSanitizedPhonePlusOnlyAllowedAtStart() {
        // 非开头的 + 应被丢弃。
        assertEquals("123456", CrisisDialService.sanitizedPhone("123+456"))
    }

    @Test
    fun testSanitizedPhoneEmptyOrNullReturnsNull() {
        // 空字符串/纯符号/null 清洗后视为号码缺失。
        assertNull(CrisisDialService.sanitizedPhone(null))
        assertNull(CrisisDialService.sanitizedPhone(""))
        assertNull(CrisisDialService.sanitizedPhone("--() "))
    }

    // ---- D3 CrisisDialService：动作构造与降级（R12 号码缺失不崩）----

    @Test
    fun testCallActionMissingNumber() {
        // 号码缺失 → MissingNumber（UI 引导去填，不崩）。
        assertEquals(CrisisDialService.Action.MissingNumber, CrisisDialService.callAction(null))
        assertEquals(CrisisDialService.Action.MissingNumber, CrisisDialService.callAction("  "))
    }

    @Test
    fun testCallActionBuildsTelUri() {
        val action = CrisisDialService.callAction("138 0013 8000")
        assertTrue(action is CrisisDialService.Action.Open)
        assertEquals("tel:13800138000", (action as CrisisDialService.Action.Open).uri)
    }

    @Test
    fun testMessageActionPrefillsHelpBodyAndEncodes() {
        // 短信动作：smsto: scheme + body 编码，号码缺失时降级。
        val action = CrisisDialService.messageAction("13800138000")
        assertTrue(action is CrisisDialService.Action.Open)
        val uri = (action as CrisisDialService.Action.Open).uri
        assertTrue(uri.startsWith("smsto:13800138000?body="))
        // 中文/空格应被百分号编码，且不含原始空格。
        assertFalse(uri.contains(" "))
        assertEquals(CrisisDialService.Action.MissingNumber, CrisisDialService.messageAction(null))
    }

    @Test
    fun testEmergencyServiceActionAlwaysDialsConstant() {
        // 急救号码固定走常量，永远可拨（R7 置顶）。
        val action = CrisisDialService.emergencyServiceAction()
        assertTrue(action is CrisisDialService.Action.Open)
        assertEquals("tel:${AppConstants.EMERGENCY_SERVICE_NUMBER}", (action as CrisisDialService.Action.Open).uri)
    }

    @Test
    fun testDefaultHelpMessageHasNoForbiddenAdvice() {
        // 预填求助文案不得含医疗建议口吻（R5/R6）。
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(CrisisDialService.DEFAULT_HELP_MESSAGE))
    }

    // ---- D5 SafetyCardMigration：旧单一计划 → 多张安全卡 ----

    @Test
    fun testMigrateSkipsEmptyFields() {
        // 空计划迁移结果为空（不生成空卡）。
        assertTrue(SafetyCardMigration.migrate(SafetyPlanDTO(
            groundingSteps = "",
            safetySentence = ""
        )).isEmpty())
    }

    @Test
    fun testMigrateConvertsFilledFieldsToCards() {
        val now = Instant.now()
        val plan = SafetyPlanDTO(
            neededHelpDuringAnxiety = "陪我坐一会",
            groundingSteps = "慢慢呼气",
            safetySentence = "这是一阵波动",
            // 紧急联系人不进安全卡（属联系方式，不是安全卡正文）。
            emergencyContactName = "妈妈",
            emergencyContactPhone = "123"
        )
        val cards = SafetyCardMigration.migrate(plan, now)

        // 三个非空叙述字段 → 三张卡，sortOrder 连续从 0 递增。
        assertEquals(3, cards.size)
        assertEquals(listOf(0, 1, 2), cards.map { it.sortOrder })
        assertEquals(now, cards.first().createdAt)
        // 卡片内容来自对应字段。
        assertTrue(cards.any { it.content == "陪我坐一会" })
        assertTrue(cards.any { it.content == "慢慢呼气" })
        // 紧急联系人姓名/电话不应出现在任何卡的正文里。
        assertFalse(cards.any { it.content.contains("妈妈") || it.content.contains("123") })
        // 每张卡都带触发场景标签（用于危机界面分组）。
        assertTrue(cards.all { it.triggerTags.isNotEmpty() })
    }

    @Test
    fun testMigratedCardsAreCompliant() {
        // 迁移产出的卡片标题/正文不得命中禁用表达（R5/R6）。默认计划含 grounding/safety 句。
        val cards = SafetyCardMigration.migrate(SafetyPlanDTO())
        cards.forEach { card ->
            assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(card.title))
            assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(card.content))
        }
    }

    // ---- 危机界面文案合规（R5/R6/R7）----

    @Test
    fun testCrisisTopNoticePrioritizesEmergencyHelp() {
        // 危机顶部固定提示必须把「急救/医生」放在最前面（R7），且不含医疗建议禁词（R5/R6）。
        val notice = AppConstants.CRISIS_TOP_NOTICE
        assertTrue(notice.contains("急救") || notice.contains("医生"))
        assertEquals(emptyList<String>(), SafetyTextPolicy.forbiddenMatches(notice))
    }

    @Test
    fun testEmergencyConstantsAlignWithIos() {
        // 急救号码/标签与 iOS 逐值对齐（R9）。
        assertEquals("120", AppConstants.EMERGENCY_SERVICE_NUMBER)
        assertEquals("急救电话 120", AppConstants.EMERGENCY_SERVICE_LABEL)
    }
}
