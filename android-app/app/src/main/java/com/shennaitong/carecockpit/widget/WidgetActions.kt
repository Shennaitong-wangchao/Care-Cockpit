package com.shennaitong.carecockpit.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import com.shennaitong.carecockpit.MainActivity
import com.shennaitong.carecockpit.ui.navigation.DeepLink

/**
 * Widget 点击动作工厂。所有 Widget 点击都拉起 [MainActivity] 并带上 `carecockpit://` 深链，
 * 由 App 内 navigation 解析跳转（纯本机，绝不联网，守 R1）。
 *
 * 关键点：
 *  - Intent 显式指向 MainActivity（不依赖系统按 scheme 匹配），即使未注册 intent-filter 也能跳。
 *  - FLAG_ACTIVITY_NEW_TASK + singleTop：从桌面/锁屏启动复用同一 App 实例（见 MainActivity.onNewIntent）。
 *  - 深链消费在 RootScreen 主界面层完成，锁屏/onboarding 时挂起，绝不绕过隐私锁。
 */
internal object WidgetActions {

    /** 构造一个「拉起 App + 深链」的 Glance Action。[uriString] 见 [DeepLink]。 */
    fun launchDeepLink(context: Context, uriString: String): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(uriString)
            // 从 Widget（非 Activity 上下文）启动需要 NEW_TASK；singleTop 由 Manifest launchMode 保证复用。
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return actionStartActivity(intent)
    }
}
