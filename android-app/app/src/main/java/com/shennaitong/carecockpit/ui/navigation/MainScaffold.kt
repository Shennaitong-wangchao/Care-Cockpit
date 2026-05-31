package com.shennaitong.carecockpit.ui.navigation

import android.content.Intent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shennaitong.carecockpit.ui.dashboard.DashboardScreen
import com.shennaitong.carecockpit.ui.records.RecordsHomeScreen
import com.shennaitong.carecockpit.ui.report.ReportScreen
import com.shennaitong.carecockpit.ui.settings.SettingsScreen

// 底部 4 个 Tab，对应 iOS MainTabView 的 MainTab。
private enum class TopTab(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD(Routes.DASHBOARD, "今日", Icons.Filled.Speed),
    RECORDS(Routes.RECORDS, "记录", Icons.AutoMirrored.Filled.ListAlt),
    REPORT(Routes.REPORT, "复查包", Icons.Filled.Description),
    SETTINGS(Routes.SETTINGS, "设置", Icons.Filled.Settings)
}

// 主容器：底部导航 + 每个 Tab 内嵌一个 NavHost 处理二级页 push。
// 这里用单 NavHost + 顶层 tab 切换（切 tab 用 popUpTo startDestination 保持单实例）。
// deepLinkIntent：来自 Widget/快捷方式的深链，进入主界面后解析并跳转，跳转后回调清空（避免重复）。
@Composable
fun MainScaffold(
    navController: NavHostController = rememberNavController(),
    deepLinkIntent: Intent? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 消费深链：用 NavController.handleDeepLink 让 navigation 库按已注册的 navDeepLink 路由跳转。
    // 无法识别/无数据的 Intent 安全忽略（R12），不崩。
    LaunchedEffect(deepLinkIntent) {
        val intent = deepLinkIntent ?: return@LaunchedEffect
        val resolved = DeepLink.resolveRoute(intent.data)
        if (resolved != null) {
            // 用已注册的深链路由跳转；危机界面/表单都是独立目的地，直接 navigate 即可。
            navController.navigate(resolved)
        }
        // 无论是否命中都消费，防止重组重复处理。
        onDeepLinkConsumed()
    }

    // 只有在 4 个 Tab 根页时显示底部栏；进入二级页（列表/表单/子页）时隐藏。
    val showBottomBar = TopTab.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val dest = navBackStackEntry?.destination
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = dest?.hierarchy?.any { it.route == tab.route } == true,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        CareCockpitNavHost(
            navController = navController,
            modifier = androidx.compose.ui.Modifier.padding(padding)
        )
    }
}
