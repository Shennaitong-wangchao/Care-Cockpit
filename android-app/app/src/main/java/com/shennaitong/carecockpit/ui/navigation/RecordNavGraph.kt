package com.shennaitong.carecockpit.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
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

// 五类记录列表 + 药房。列表回调：onAddClick / onItemClick(id) / onBack。
fun NavGraphBuilder.recordListGraph(
    navController: NavHostController,
    toForm: (base: String, id: String?) -> Unit
) {
    composable(Routes.CHECK_IN_LIST) {
        DailyCheckInListScreen(
            onAddClick = { toForm(Routes.CHECK_IN_FORM, null) },
            onItemClick = { id -> toForm(Routes.CHECK_IN_FORM, id) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(Routes.EPISODE_LIST) {
        AnxietyEpisodeListScreen(
            onAddClick = { toForm(Routes.EPISODE_FORM, null) },
            onItemClick = { id -> toForm(Routes.EPISODE_FORM, id.toString()) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(Routes.MEDICATION_LIST) {
        MedicationLogListScreen(
            onAddClick = { toForm(Routes.MEDICATION_FORM, null) },
            onItemClick = { id -> toForm(Routes.MEDICATION_FORM, id.toString()) },
            onPharmacyClick = { navController.navigate(Routes.PHARMACY) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(Routes.SLEEP_LIST) {
        SleepSessionListScreen(
            onAddClick = { toForm(Routes.SLEEP_FORM, null) },
            onItemClick = { id -> toForm(Routes.SLEEP_FORM, id) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(Routes.FRICTION_LIST) {
        StudyFrictionListScreen(
            onAddClick = { toForm(Routes.FRICTION_FORM, null) },
            onItemClick = { id -> toForm(Routes.FRICTION_FORM, id) },
            onBack = { navController.popBackStack() }
        )
    }
    composable(Routes.PHARMACY) {
        PharmacyMenuScreen(onBack = { navController.popBackStack() })
    }
}

// 五类记录表单。统一带可选 ?id= 参数；表单回调：onSaved / onCancel。
// 每个表单额外注册一条快记深链（A4 Widget / A5 快捷方式），深链进新增模式（不带 id）。
fun NavGraphBuilder.recordFormGraph(navController: NavHostController) {
    val idArg = listOf(navArgument(Routes.ARG_ID) {
        type = NavType.StringType; nullable = true; defaultValue = null
    })

    composable(
        "${Routes.CHECK_IN_FORM}?${Routes.ARG_ID}={${Routes.ARG_ID}}",
        arguments = idArg,
        deepLinks = listOf(navDeepLink { uriPattern = DeepLink.recordUri(DeepLink.TYPE_CHECK_IN) })
    ) {
        DailyCheckInFormScreen(onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
    }
    composable(
        "${Routes.EPISODE_FORM}?${Routes.ARG_ID}={${Routes.ARG_ID}}",
        arguments = idArg,
        deepLinks = listOf(navDeepLink { uriPattern = DeepLink.recordUri(DeepLink.TYPE_EPISODE) })
    ) {
        AnxietyEpisodeFormScreen(onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
    }
    composable(
        "${Routes.MEDICATION_FORM}?${Routes.ARG_ID}={${Routes.ARG_ID}}",
        arguments = idArg,
        deepLinks = listOf(navDeepLink { uriPattern = DeepLink.recordUri(DeepLink.TYPE_MEDICATION) })
    ) {
        MedicationLogFormScreen(onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
    }
    composable(
        "${Routes.SLEEP_FORM}?${Routes.ARG_ID}={${Routes.ARG_ID}}",
        arguments = idArg,
        deepLinks = listOf(navDeepLink { uriPattern = DeepLink.recordUri(DeepLink.TYPE_SLEEP) })
    ) {
        SleepSessionFormScreen(onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
    }
    composable(
        "${Routes.FRICTION_FORM}?${Routes.ARG_ID}={${Routes.ARG_ID}}",
        arguments = idArg,
        deepLinks = listOf(navDeepLink { uriPattern = DeepLink.recordUri(DeepLink.TYPE_FRICTION) })
    ) {
        StudyFrictionFormScreen(onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
    }
}
