package com.shennaitong.carecockpit

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shennaitong.carecockpit.domain.privacy.AppLifecyclePhase
import com.shennaitong.carecockpit.ui.root.RootScreen
import com.shennaitong.carecockpit.ui.root.RootViewModel
import com.shennaitong.carecockpit.ui.theme.CareCockpitTheme
import dagger.hilt.android.AndroidEntryPoint

// 对应 iOS CareCockpitApp + RootView 宿主。
// 用 FragmentActivity（BiometricPrompt 要求），承载 Compose RootScreen，并把生命周期映射到锁屏策略。
// launchMode=singleTop（见 Manifest）：Widget/快捷方式深链在 App 已运行时复用同一实例，由 onNewIntent 转发。
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    // 当前待处理的深链 Intent。冷启动取自 onCreate，热启动由 onNewIntent 更新；Compose 侧观察并消费。
    private var pendingIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingIntent = intent
        setContent {
            CareCockpitTheme {
                // RootScreen 用自己的 hiltViewModel；这里再取同一个 VM 实例驱动生命周期。
                val rootViewModel: RootViewModel = hiltViewModel()
                ObserveLifecycle(rootViewModel)
                RootScreen(
                    viewModel = rootViewModel,
                    deepLinkIntent = pendingIntent,
                    // 深链被导航消费后清空，避免重组时重复跳转。
                    onDeepLinkConsumed = { pendingIntent = null }
                )
            }
        }
    }

    // App 已运行时收到新的深链（Widget/快捷方式再次触发）。singleTop 下复用本实例。
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntent = intent
    }
}

// 把 Android 生命周期事件映射为 AppLifecyclePhase，驱动 AppLockPolicy（对应 iOS scenePhase onChange）。
@androidx.compose.runtime.Composable
private fun ObserveLifecycle(viewModel: RootViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val phase = when (event) {
                Lifecycle.Event.ON_RESUME -> AppLifecyclePhase.ACTIVE
                Lifecycle.Event.ON_PAUSE -> AppLifecyclePhase.INACTIVE
                Lifecycle.Event.ON_STOP -> AppLifecyclePhase.BACKGROUND
                else -> null
            }
            if (phase != null) viewModel.onLifecyclePhaseChanged(phase)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
