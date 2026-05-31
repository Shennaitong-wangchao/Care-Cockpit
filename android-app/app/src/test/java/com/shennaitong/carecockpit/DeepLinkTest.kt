package com.shennaitong.carecockpit

import android.net.Uri
import com.shennaitong.carecockpit.ui.navigation.DeepLink
import com.shennaitong.carecockpit.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * WS-4.3/4.4 深链解析单测（Widget / 快捷方式 / App Actions 共用同一套深链契约）。
 * 验证：
 *  - 五类记录快记深链各自映射到正确表单路由；
 *  - 危机深链映射到危机界面（D2，守 R7）；
 *  - URI 构造与解析往返一致（roundtrip）；
 *  - 非法/陌生/null 链接安全返回 null（R12，调用方忽略不崩）；
 *  - 大小写不敏感。
 * 用 Robolectric 因为依赖 android.net.Uri。与 iOS 深链解析测试对拍（scheme/host/type 命名一致）。
 */
@RunWith(RobolectricTestRunner::class)
class DeepLinkTest {

    @Test
    fun testRecordDeepLinksMapToForms() {
        assertEquals(Routes.CHECK_IN_FORM, DeepLink.resolveRoute(Uri.parse("carecockpit://record/checkin")))
        assertEquals(Routes.EPISODE_FORM, DeepLink.resolveRoute(Uri.parse("carecockpit://record/episode")))
        assertEquals(Routes.MEDICATION_FORM, DeepLink.resolveRoute(Uri.parse("carecockpit://record/medication")))
        assertEquals(Routes.SLEEP_FORM, DeepLink.resolveRoute(Uri.parse("carecockpit://record/sleep")))
        assertEquals(Routes.FRICTION_FORM, DeepLink.resolveRoute(Uri.parse("carecockpit://record/friction")))
    }

    @Test
    fun testCrisisDeepLinkMapsToCrisis() {
        assertEquals(Routes.CRISIS, DeepLink.resolveRoute(Uri.parse("carecockpit://crisis")))
    }

    @Test
    fun testRecordUriRoundtrip() {
        // recordUri 构造的链接必须能被 resolveRoute 还原到对应表单。
        assertEquals(
            Routes.EPISODE_FORM,
            DeepLink.resolveRoute(Uri.parse(DeepLink.recordUri(DeepLink.TYPE_EPISODE)))
        )
        assertEquals(
            Routes.CRISIS,
            DeepLink.resolveRoute(Uri.parse(DeepLink.crisisUri()))
        )
    }

    @Test
    fun testSchemeIsCaseInsensitive() {
        assertEquals(Routes.CRISIS, DeepLink.resolveRoute(Uri.parse("CareCockpit://crisis")))
        assertEquals(Routes.EPISODE_FORM, DeepLink.resolveRoute(Uri.parse("carecockpit://record/EPISODE")))
    }

    @Test
    fun testUnknownLinksReturnNull() {
        // 陌生 scheme、陌生 host、陌生记录类型、缺类型、null —— 全部安全返回 null（R12）。
        assertNull(DeepLink.resolveRoute(Uri.parse("https://example.com/record/episode")))
        assertNull(DeepLink.resolveRoute(Uri.parse("carecockpit://unknown")))
        assertNull(DeepLink.resolveRoute(Uri.parse("carecockpit://record/unknownType")))
        assertNull(DeepLink.resolveRoute(Uri.parse("carecockpit://record")))
        assertNull(DeepLink.resolveRoute(null))
    }
}
