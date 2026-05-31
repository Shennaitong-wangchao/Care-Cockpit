package com.shennaitong.carecockpit.ui.navigation

import android.net.Uri

/**
 * 应用深链（deep link）契约。供 Widget / App Actions / 快捷方式跳转进 App 内对应页面。
 *
 * 设计取舍：
 *  - 用自定义 scheme `carecockpit://`，纯本机跳转，绝不触发联网（R1）。
 *  - 深链只映射到「已存在的 in-app 路由」（[Routes]），不新开页面语义，保证两端行为一致（R9）。
 *  - 无法识别的链接一律返回 null，由调用方忽略，绝不崩（R12）。
 *
 * iOS 对齐：iOS 用 `carecockpit://` + WidgetKit `widgetURL` / App Intents，主机段命名一致：
 *   - carecockpit://record/{type}   快记进表单（A4 / A5）
 *   - carecockpit://crisis          直达危机界面（D2，守 R7）
 */
object DeepLink {

    const val SCHEME = "carecockpit"

    // 主机段（与 iOS 逐字对齐）。
    const val HOST_RECORD = "record"
    const val HOST_CRISIS = "crisis"

    // record 下的记录类型路径段（对齐五类记录表单）。
    const val TYPE_CHECK_IN = "checkin"
    const val TYPE_EPISODE = "episode"
    const val TYPE_MEDICATION = "medication"
    const val TYPE_SLEEP = "sleep"
    const val TYPE_FRICTION = "friction"

    /** 构造一条快记深链 URI 字符串（Widget / 快捷方式用）。type 见 TYPE_*。 */
    fun recordUri(type: String): String = "$SCHEME://$HOST_RECORD/$type"

    /** 危机界面深链 URI 字符串（D2 危机 Widget 用）。 */
    fun crisisUri(): String = "$SCHEME://$HOST_CRISIS"

    /**
     * 把外部传入的深链 [uri] 解析为 App 内导航路由（[Routes] 常量）。
     * 不认识的链接返回 null（调用方忽略，不崩）。
     */
    fun resolveRoute(uri: Uri?): String? {
        if (uri == null || !uri.scheme.equals(SCHEME, ignoreCase = true)) return null
        return when (uri.host?.lowercase()) {
            HOST_CRISIS -> Routes.CRISIS
            HOST_RECORD -> resolveRecordRoute(uri.pathSegments.firstOrNull())
            else -> null
        }
    }

    // record/{type} → 对应表单路由（新增模式，不带 id）。
    private fun resolveRecordRoute(type: String?): String? = when (type?.lowercase()) {
        TYPE_CHECK_IN -> Routes.CHECK_IN_FORM
        TYPE_EPISODE -> Routes.EPISODE_FORM
        TYPE_MEDICATION -> Routes.MEDICATION_FORM
        TYPE_SLEEP -> Routes.SLEEP_FORM
        TYPE_FRICTION -> Routes.FRICTION_FORM
        else -> null
    }
}
