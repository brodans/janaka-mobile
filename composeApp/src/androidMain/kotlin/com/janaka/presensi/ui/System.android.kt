package com.janaka.presensi.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.janaka.presensi.ui.components.LocalSnackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

private fun Context.has(name: String) =
    ContextCompat.checkSelfPermission(this, name) == PackageManager.PERMISSION_GRANTED

@Composable
actual fun rememberPermissions(vararg permissions: AppPermission): PermissionRequest {
    val context = LocalContext.current
    val needed = remember {
        permissions.flatMap {
            when (it) {
                AppPermission.CAMERA -> listOf(Manifest.permission.CAMERA)
                AppPermission.LOCATION -> listOf(Manifest.permission.ACCESS_FINE_LOCATION)
                AppPermission.NOTIFICATIONS ->
                    if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS)
                    else emptyList()
            }
        }
    }
    var granted by remember { mutableStateOf(needed.all(context::has)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = needed.all(context::has)
            val activity = context.activity()
            // Android tidak menampilkan dialog lagi setelah penolakan kedua.
            denied =
                !granted &&
                    activity != null &&
                    needed.any {
                        !context.has(it) &&
                            !ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
                    }
        }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = needed.all(context::has) }
    return PermissionRequest(granted, denied) {
        // Lokasi presisi harus diminta bersama lokasi perkiraan.
        val ask =
            if (Manifest.permission.ACCESS_FINE_LOCATION in needed)
                needed + Manifest.permission.ACCESS_COARSE_LOCATION
            else needed
        if (ask.isNotEmpty()) launcher.launch(ask.toTypedArray())
    }
}

@Composable
actual fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null)
                scope.launch {
                    val jpeg =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver
                                    .openInputStream(uri)
                                    ?.use { it.readBytes() }
                                    ?.let { decodeImage(it, 1600) }
                                    ?.toJpeg(85)
                            }
                                .getOrNull()
                        }
                    if (jpeg != null) onPicked(jpeg)
                    else snackbar.showSnackbar("Gambar tidak dapat dibuka. Pilih foto lain.")
                }
        }
    return {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

@Composable
actual fun SystemBars(darkIcons: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = view.context.activity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkIcons
    }
}
