package com.janaka.presensi

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.janaka.presensi.ui.JanakaApp

class MainActivity : ComponentActivity() {
    /** Tujuan dari pintasan, widget, atau notifikasi; disaring lagi oleh navigasi. */
    private var target by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Tanpa ini Android melapisi bilah navigasi tiga tombol dengan warna abu-abu.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        if (savedInstanceState == null) target = intent.getStringExtra(TARGET)
        setContent { JanakaApp(target, { target = null }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        target = intent.getStringExtra(TARGET)
    }

    companion object {
        const val TARGET = "target"
    }
}
