package com.janaka.presensi.ui.account

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.PinResult
import com.janaka.presensi.domain.Validation
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.SystemBars
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.LocalHaptics
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.pressable
import com.janaka.presensi.ui.rememberBiometric
import com.janaka.presensi.ui.theme.Brand
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.painterResource

const val PIN_LENGTH = 6

/** Papan angka bersama untuk membuka kunci dan membuat PIN. */
@Composable
fun PinPad(
    title: String,
    message: String?,
    error: Boolean,
    onBiometric: (() -> Unit)?,
    enabled: Boolean,
    onComplete: (String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    val haptics = LocalHaptics.current
    val submit by rememberUpdatedState(onComplete)
    LaunchedEffect(pin) {
        if (pin.length == PIN_LENGTH) {
            delay(120)
            submit(pin)
            pin = ""
        }
    }
    LaunchedEffect(message, error) {
        if (!error || message == null) return@LaunchedEffect
        haptics?.reject()
        listOf(14f, -12f, 9f, -6f, 0f).forEach { shake.animateTo(it, tween(55)) }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            message.orEmpty(),
            Modifier.heightIn(min = 44.dp).padding(top = 6.dp),
            color = if (error) Color(0xFFFFB4AB) else Brand.Cream,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Row(
            Modifier.padding(vertical = 18.dp)
                .graphicsLayer { translationX = shake.value.dp.toPx() }
                .semantics { contentDescription = "${pin.length} dari $PIN_LENGTH angka terisi" },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(PIN_LENGTH) { i ->
                val filled by
                    animateFloatAsState(
                        if (i < pin.length) 1f else 0f,
                        spring(stiffness = Spring.StiffnessMedium),
                    )
                Box(
                    Modifier.size(16.dp).clip(CircleShape).background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(16.dp)
                            .graphicsLayer {
                                scaleX = filled
                                scaleY = filled
                            }
                            .clip(CircleShape)
                            .background(Brand.Gold)
                    )
                }
            }
        }
        listOf("123", "456", "789").forEach { row ->
            Row {
                row.forEach { n ->
                    Key("$n", enabled) {
                        if (pin.length < PIN_LENGTH) {
                            haptics?.tick()
                            pin += n
                        }
                    }
                }
            }
        }
        Row {
            if (onBiometric != null)
                IconKey(Icons.Rounded.Fingerprint, "Gunakan biometrik", enabled, onBiometric)
            else Spacer(Modifier.size(92.dp, 76.dp))
            Key("0", enabled) {
                if (pin.length < PIN_LENGTH) {
                    haptics?.tick()
                    pin += "0"
                }
            }
            IconKey(
                Icons.AutoMirrored.Rounded.Backspace,
                "Hapus angka",
                enabled && pin.isNotEmpty(),
            ) {
                pin = pin.dropLast(1)
            }
        }
    }
}

@Composable
private fun Key(text: String, enabled: Boolean, onClick: () -> Unit) =
    Box(Modifier.size(92.dp, 76.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(66.dp)
                .clip(CircleShape)
                .background(Color(0x1FFFFFFF))
                .pressable(enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                color = if (enabled) Color.White else Color(0x66FFFFFF),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }

@Composable
private fun IconKey(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) =
    Box(Modifier.size(92.dp, 76.dp), contentAlignment = Alignment.Center) {
        IconButton(onClick, Modifier.size(66.dp), enabled = enabled) {
            Icon(
                icon,
                label,
                Modifier.size(28.dp),
                tint = if (enabled) Color.White else Color(0x66FFFFFF),
            )
        }
    }

@Composable
fun LockScreen(app: AppViewModel) {
    SystemBars(darkIcons = false)
    val prefs by app.preferences.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableIntStateOf(0) }
    var forgot by remember { mutableStateOf(false) }
    val scan = rememberBiometric(app::unlock)?.takeIf { prefs.biometric }
    LaunchedEffect(scan != null) { scan?.invoke() }
    LaunchedEffect(wait > 0) {
        while (wait > 0) {
            delay(1_000)
            wait--
        }
        if (message != null) message = null
    }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep)))
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(Res.drawable.logo_janaka), null, Modifier.size(84.dp))
        Spacer(Modifier.height(20.dp))
        PinPad(
            "Masukkan PIN",
            if (wait > 0) "Terlalu banyak percobaan. Tunggu $wait detik." else message,
            message != null,
            scan,
            wait == 0,
        ) { pin ->
            when (val r = app.unlock(pin)) {
                PinResult.Correct -> message = null
                is PinResult.Wrong -> message = "PIN salah. Sisa ${r.left} percobaan."
                is PinResult.Locked -> {
                    wait = r.seconds
                    message = "Terkunci"
                }
            }
        }
        TextButton({ forgot = true }) { Text("Lupa PIN", color = Brand.GoldSoft) }
    }
    if (forgot)
        ConfirmDialog(
            "Lupa PIN?",
            "Keluar dari akun akan menghapus PIN. Anda perlu masuk lagi dengan kata sandi. Kiriman yang masih antre tetap tersimpan.",
            "Keluar dari akun",
            true,
            { forgot = false },
        ) {
            app.logout()
        }
}

/** Membuat PIN dengan mengetiknya dua kali. */
@Composable
fun PinSetupScreen(app: AppViewModel, onBack: () -> Unit, onDone: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>("Dipakai setiap kali aplikasi dibuka") }
    var error by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep)))
            .systemBarsPadding()
            .padding(12.dp)
    ) {
        IconButton(onBack) { Icon(Icons.Rounded.Close, "Batal", tint = Color.White) }
        Spacer(Modifier.weight(1f))
        PinPad(
            if (first == null) "Buat PIN 6 angka" else "Ulangi PIN",
            message,
            error,
            null,
            true,
        ) { pin ->
            val chosen = first
            val problem = Validation.pin(pin)
            when {
                chosen == null && problem != null -> {
                    error = true
                    message = problem
                }
                chosen == null -> {
                    first = pin
                    error = false
                    message = "Ketik PIN yang sama sekali lagi"
                }
                chosen != pin -> {
                    first = null
                    error = true
                    message = "PIN tidak sama. Mulai dari awal."
                }
                else -> {
                    app.enableLock(pin)
                    onDone("Kunci aplikasi aktif.")
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}
