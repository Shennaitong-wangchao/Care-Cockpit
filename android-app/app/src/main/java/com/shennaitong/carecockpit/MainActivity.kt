package com.shennaitong.carecockpit

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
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
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CareCockpitTheme {
                // RootScreen 用自己的 hiltViewModel；这里再取同一个 VM 实例驱动生命周期。
                val rootViewModel: RootViewModel = hiltViewModel()
                ObserveLifecycle(rootViewModel)
                RootScreen(viewModel = rootViewModel)
            }
        }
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
