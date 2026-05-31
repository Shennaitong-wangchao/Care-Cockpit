package com.shennaitong.carecockpit.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import android.content.Context
import androidx.glance.GlanceId
import com.shennaitong.carecockpit.ui.navigation.DeepLink

/**
 * A4 主屏快记 Widget（WS-4.3）。桌面一键记一笔，不进 App 首页——直接深链进对应记录表单。
 *
 * 设计：
 *  - 无状态、无数据读取：Widget 只展示固定快记入口，点击拉起 App 深链。这样：
 *      1. 不需要 Hilt/数据库注入（避开 KSP/Hilt 在 Glance 里的复杂度）；
 *      2. 渲染绝不依赖运行时数据，能力缺失也不空屏（R12）；
 *      3. 纯本机跳转，绝不联网（R1）。
 *  - 提供最高频的两类快记：发作、用药（与 Dashboard 快记入口口径一致）。
 */
class QuickRecordWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                QuickRecordContent(context)
            }
        }
    }
}

@Composable
private fun QuickRecordContent(context: Context) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .padding(12.dp)
    ) {
        Text(
            text = "快速记录",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickButton(
                label = "记发作",
                modifier = GlanceModifier.defaultWeight(),
                action = WidgetActions.launchDeepLink(context, DeepLink.recordUri(DeepLink.TYPE_EPISODE))
            )
            Spacer(GlanceModifier.width(8.dp))
            QuickButton(
                label = "记用药",
                modifier = GlanceModifier.defaultWeight(),
                action = WidgetActions.launchDeepLink(context, DeepLink.recordUri(DeepLink.TYPE_MEDICATION))
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            QuickButton(
                label = "记打卡",
                modifier = GlanceModifier.defaultWeight(),
                action = WidgetActions.launchDeepLink(context, DeepLink.recordUri(DeepLink.TYPE_CHECK_IN))
            )
            Spacer(GlanceModifier.width(8.dp))
            QuickButton(
                label = "记睡眠",
                modifier = GlanceModifier.defaultWeight(),
                action = WidgetActions.launchDeepLink(context, DeepLink.recordUri(DeepLink.TYPE_SLEEP))
            )
        }
    }
}

@Composable
private fun QuickButton(
    label: String,
    action: androidx.glance.action.Action,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .height(44.dp)
            .background(GlanceTheme.colors.primaryContainer)
            .clickable(action),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onPrimaryContainer,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

/** A4 快记 Widget 的 AppWidgetProvider（Manifest 中声明 receiver）。 */
class QuickRecordWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickRecordWidget()
}
