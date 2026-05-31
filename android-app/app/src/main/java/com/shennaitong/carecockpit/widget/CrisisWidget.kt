package com.shennaitong.carecockpit.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.shennaitong.carecockpit.ui.navigation.DeepLink

/**
 * D2 危机 Widget（WS-4.3）。桌面/锁屏一键直达危机界面（CrisisScreen），守 R7：
 *  - 整块 Widget 即一个大号点击区，文案明确指向「需要帮助」，降低 panic 时的操作成本。
 *  - 点击深链直达危机界面，那里「立即拨打急救」永远置顶（R7 在 CrisisScreen 内保证）。
 *  - 无状态、无数据依赖：渲染绝不出错、绝不空屏（R12），纯本机跳转（R1）。
 *
 * 注意：Widget 自身不直接拨号——拨号动作在危机界面内完成，避免误触直接外呼，也保持单一入口口径。
 */
class CrisisWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                CrisisWidgetContent(context)
            }
        }
    }
}

@Composable
private fun CrisisWidgetContent(context: Context) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            // 急救红高对比背景，危机时一眼可辨。整块可点。
            .background(GlanceTheme.colors.errorContainer)
            .clickable(WidgetActions.launchDeepLink(context, DeepLink.crisisUri()))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "需要帮助",
            style = TextStyle(
                color = GlanceTheme.colors.onErrorContainer,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "点这里直达求助与急救",
            style = TextStyle(color = GlanceTheme.colors.onErrorContainer)
        )
    }
}

/** D2 危机 Widget 的 AppWidgetProvider（Manifest 中声明 receiver）。 */
class CrisisWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CrisisWidget()
}
