package com.janaka.presensi

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/** Menjalankan aplikasi asli dengan sumber data contoh, tanpa akun dan tanpa Firebase. */
class WalkRunner : AndroidJUnitRunner() {
    override fun newApplication(loader: ClassLoader, name: String, context: Context): Application =
        super.newApplication(loader, WalkApplication::class.java.name, context)
}

class WalkApplication : JanakaApplication() {
    override val overrides = listOf(sampleModule)
}
