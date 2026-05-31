package com.shennaitong.carecockpit.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.shennaitong.carecockpit.ui.dashboard.DashboardScreen
import com.shennaitong.carecockpit.ui.insights.InsightCardsScreen
import com.shennaitong.carecockpit.ui.records.RecordsHomeScreen
import com.shennaitong.carecockpit.ui.records.checkin.DailyCheckInFormScreen
import com.shennaitong.carecockpit.ui.records.checkin.DailyCheckInListScreen
import com.shennaitong.carecockpit.ui.records.episode.AnxietyEpisodeFormScreen
import com.shennaitong.carecockpit.ui.records.episode.AnxietyEpisodeListScreen
import com.shennaitong.carecockpit.ui.records.friction.StudyFrictionFormScreen
import com.shennaitong.carecockpit.ui.records.friction.StudyFrictionListScreen
import com.shennaitong.carecockpit.ui.records.medication.MedicationLogFormScreen
import com.shennaitong.carecockpit.ui.records.medication.MedicationLogListScreen
import com.shennaitong.carecockpit.ui.records.pharmacy.PharmacyMenuScreen
import com.shennaitong.carecockpit.ui.records.sleep.SleepSessionFormScreen
import com.shennaitong.carecockpit.ui.records.sleep.SleepSessionListScreen
import com.shennaitong.carecockpit.ui.records.voice.VoiceQuickNoteScreen
import com.shennaitong.carecockpit.ui.report.ReportScreen
import com.shennaitong.carecockpit.ui.review.WeeklyReviewScreen
import com.shennaitong.carecockpit.ui.safety.SafetyPlanScreen
import com.shennaitong.carecockpit.ui.safety.cards.SafetyCardsScreen
import com.shennaitong.carecockpit.ui.safety.crisis.CrisisScreen
import com.shennaitong.carecockpit.ui.safety.emergency.EmergencyInfoScreen
import com.shennaitong.carecockpit.ui.settings.ReminderSettingsScreen
import com.shennaitong.carecockpit.ui.settings.SettingsScreen
import com.shennaitong.carecockpit.ui.settings.backup.BackupRestoreScreen
import com.shennaitong.carecockpit.ui.settings.datasource.DataSourceScreen
import com.shennaitong.carecockpit.ui.trends.TrendsScreen

// 完整导航图。每个屏幕用 lambda 回调驱动导航，屏幕本身不持有 NavController。
// 表单页用可选 ?id= 参数区分新增/编辑（ViewModel 通过 SavedStateHandle 读取）。
@Composable
fun CareCockpitNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    // 进入某条记录表单（id 为空表示新增）。
    fun toForm(base: String, id: String? = null) =
        navController.navigate(Routes.form(base, id))

    NavHost(
        navController = navController,
        startDestination = Routes.DASHBOARD,
        modifier = modifier
    ) {
        // ---- Tab 1: 今日仪表盘 ----
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onEditCheckIn = { id -> toForm(Routes.CHECK_IN_FORM, id) },
                onAddEpisode = { toForm(Routes.EPISODE_FORM) },
                onAddMedication = { toForm(Routes.MEDICATION_FORM) },
                onAddSleep = { toForm(Routes.SLEEP_FORM) },
                onAddFriction = { toForm(Routes.FRICTION_FORM) },
                onOpenReport = { navController.navigate(Routes.REPORT) },
                onOpenCrisis = { navController.navigate(Routes.CRISIS) }
            )
        }

        // ---- Tab 2: 记录首页 + 各列表 + 表单 ----
        composable(Routes.RECORDS) {
            RecordsHomeScreen(onNavigate = { route -> navController.navigate(route) })
        }
        recordListGraph(navController, ::toForm)
        recordFormGraph(navController)

        // A3 语音速记：按住说话 → 设备端转写 → 草稿预览 → 确认落库。
        // 降级「手动记一笔」回退到记录首页，让用户自选记录类型（守 R12，不空屏）。
        composable(Routes.VOICE_QUICK_NOTE) {
            VoiceQuickNoteScreen(
                onBack = { navController.popBackStack() },
                onManualEntry = {
                    navController.popBackStack()
                    navController.navigate(Routes.RECORDS)
                }
            )
        }

        // ---- Tab 3: 复查包（内嵌 Trends / WeeklyReview 子模式）----
        composable(Routes.REPORT) { ReportScreen() }
        composable(Routes.TRENDS) { TrendsScreen() }
        // B 桶自我洞察聚合页。「和医生聊聊」出口（R7）暂导向复查包生成，引导用户带记录就诊。
        composable(Routes.INSIGHTS) {
            InsightCardsScreen(onTalkToDoctor = { navController.navigate(Routes.REPORT) })
        }
        composable(Routes.WEEKLY_REVIEW) {
            WeeklyReviewScreen(onBack = { navController.popBackStack() })
        }

        // ---- Tab 4: 设置 + 子页 ----
        composable(Routes.SETTINGS) {
            SettingsScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable(Routes.BACKUP_RESTORE) { BackupRestoreScreen() }
        composable(Routes.REMINDER_SETTINGS) {
            ReminderSettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SAFETY_PLAN) {
            SafetyPlanScreen(onBack = { navController.popBackStack() })
        }
        // ---- Wave 3 危机时刻（D1/D4/D5/D6）----
        // 额外注册 D2 危机 Widget 深链：桌面/锁屏 Widget 一键直达危机界面（守 R7）。
        composable(
            Routes.CRISIS,
            deepLinks = listOf(navDeepLink { uriPattern = DeepLink.crisisUri() })
        ) {
            CrisisScreen(
                onBack = { navController.popBackStack() },
                onEditSafetyCards = { navController.navigate(Routes.SAFETY_CARDS) },
                onEditEmergencyInfo = { navController.navigate(Routes.EMERGENCY_INFO) },
                // 紧急联系人号码缺失时，引导去设置页填写（AppSettings.emergencyContact* 在那里编辑，对齐 D3 数据源）。
                onFillEmergencyContact = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.SAFETY_CARDS) {
            SafetyCardsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.EMERGENCY_INFO) {
            EmergencyInfoScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DATA_SOURCE) {
            DataSourceScreen(onBack = { navController.popBackStack() })
        }
    }
}
