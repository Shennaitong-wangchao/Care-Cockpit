package com.shennaitong.carecockpit.ui.lock

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.shennaitong.carecockpit.privacy.BiometricAuthenticator
import com.shennaitong.carecockpit.ui.components.SafetyBanner
import com.shennaitong.carecockpit.ui.components.SafetyBannerStyle

/**
 * 应用锁屏，对应 iOS LockView + AppLockManager。
 * 进入时自动发起验证；点击「解锁」可再次发起。验证通过回调 onUnlocked。
 * 验证态与错误信息为本屏局部状态（对应 iOS AppLockManager 的 isAuthenticating/errorMessage）。
 */
@Composable
fun LockScreen(
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // BiometricPrompt 需要宿主 FragmentActivity，从 LocalContext 逐层解包获取。
    val activity = remember(context) { context.findFragmentActivity() }

    var isAuthenticating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // 发起一次设备凭据验证（对应 AppLockManager.authenticate）。
    fun authenticate() {
        if (isAuthenticating) return
        val host = activity
        if (host == null) {
            errorMessage = "验证没通过，记录还是隐藏的。"
            return
        }
        isAuthenticating = true
        errorMessage = null
        BiometricAuthenticator.authenticate(host) { success, message ->
            isAuthenticating = false
            if (success) {
                onUnlocked()
            } else {
                errorMessage = message
            }
        }
    }

    // 进入即自动验证，对应 iOS .onAppear { authenticate() }。
    LaunchedEffect(activity) {
        authenticate()
    }

    LockContent(
        isAuthenticating = isAuthenticating,
        errorMessage = errorMessage,
        onUnlock = { authenticate() },
        modifier = modifier
    )
}

// 无状态展示部分，便于预览。
@Composable
fun LockContent(
    isAuthenticating: Boolean,
    errorMessage: String?,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(56.dp)
                .clearAndSetSemantics { }
        )

        Spacer(modifier = Modifier.size(22.dp))

        Text(
            text = "已锁定",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Text(
            text = "验证通过后才能查看记录。",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            text = "紧急情况请联系家人、医生或急救。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )

        // 错误提示横幅，对应 iOS errorMessage 显示。
        if (errorMessage != null) {
            SafetyBanner(
                text = errorMessage,
                style = SafetyBannerStyle.NOTICE,
                modifier = Modifier.padding(top = 22.dp, start = 16.dp, end = 16.dp)
            )
        }

        Spacer(modifier = Modifier.size(22.dp))

        // 解锁按钮，验证中禁用并显示「验证中」。
        Button(
            onClick = onUnlock,
            enabled = !isAuthenticating,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Face,
                contentDescription = null,
                modifier = Modifier.clearAndSetSemantics { }
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(text = if (isAuthenticating) "验证中" else "解锁")
        }
    }
}

// 从 Context 逐层解包找到宿主 FragmentActivity；找不到返回 null。
private fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}
