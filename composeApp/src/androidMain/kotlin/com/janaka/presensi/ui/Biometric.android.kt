package com.janaka.presensi.ui

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/** Memakai pemindai bawaan Android 11 ke atas; versi lebih lama tetap memakai PIN. */
@Composable
actual fun rememberBiometric(onSuccess: () -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val success by rememberUpdatedState(onSuccess)
    val cancel = remember { arrayOfNulls<CancellationSignal>(1) }
    DisposableEffect(Unit) { onDispose { cancel[0]?.cancel() } }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !available(context)) return null
    return remember(context) {
        {
            cancel[0]?.cancel()
            cancel[0] = CancellationSignal().also { prompt(context, it) { success() } }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun available(context: Context) =
    context
        .getSystemService(BiometricManager::class.java)
        ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

@RequiresApi(Build.VERSION_CODES.R)
private fun prompt(context: Context, signal: CancellationSignal, onSuccess: () -> Unit) {
    val prompt =
        BiometricPrompt.Builder(context)
            .setTitle("Buka JANAKA")
            .setSubtitle("Gunakan sidik jari atau wajah")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButton("Pakai PIN", context.mainExecutor) { _, _ -> }
            .build()
    prompt.authenticate(
        signal,
        context.mainExecutor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) =
                onSuccess()
        },
    )
}
