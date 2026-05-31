package com.shennaitong.carecockpit.privacy

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.shennaitong.carecockpit.domain.privacy.AppLockManagerState

// 对应 iOS Services/Privacy/AppLockManager.swift。封装 BiometricPrompt 设备凭据验证。
// iOS 用 LAContext.deviceOwnerAuthentication（生物 + 密码兜底）；Android 用 BIOMETRIC_STRONG | DEVICE_CREDENTIAL。
object BiometricAuthenticator {

    // 设备是否可用任意凭据验证（对应 canUseDeviceAuthentication）。
    fun canAuthenticate(activity: FragmentActivity): Boolean {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return BiometricManager.from(activity).canAuthenticate(authenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        onResult: (success: Boolean, errorMessage: String?) -> Unit
    ) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (BiometricManager.from(activity).canAuthenticate(authenticators) !=
            BiometricManager.BIOMETRIC_SUCCESS
        ) {
            onResult(false, "这台设备还没设置指纹、人脸或锁屏密码，暂时打不开验证。")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(true, null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false, "验证没通过，记录还是隐藏的。")
            }

            // 单次失败不立刻判负，等用户重试或取消（与 iOS 一致：取消/错误才算失败）。
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("验证后才能查看记录。")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }
}
