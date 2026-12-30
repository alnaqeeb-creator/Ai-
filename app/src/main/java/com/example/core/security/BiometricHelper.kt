package com.example.core.security

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

object BiometricHelper {

    fun isBiometricAvailable(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                val manager = context.getSystemService(BiometricManager::class.java) ?: return false
                manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
            }
            else -> false
        }
    }

    fun showBiometricPrompt(
        context: Context,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("بصمة الإصبع تتطلب Android 9 أو أحدث، استخدم رمز PIN")
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val cancellationSignal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(context)
                .setTitle("فتح المحاسب الذكي")
                .setSubtitle("تحقق ببصمة الإصبع للوصول إلى حساباتك")
                .setNegativeButton("استخدام رمز PIN", executor) { _, _ ->
                    onError("")
                }
                .build()

            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString().orEmpty())
                    }

                    override fun onAuthenticationFailed() {
                        onError("لم يتم التعرف على البصمة، حاول مرة أخرى")
                    }
                }
            )
        } catch (e: Exception) {
            onError("تعذر تشغيل بصمة الإصبع، يرجى استخدام رمز PIN")
        }
    }
}
