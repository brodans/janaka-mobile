package com.janaka.presensi.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.Entry
import com.janaka.presensi.ui.components.EntryLine
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.SwitchEntry
import com.janaka.presensi.ui.rememberBiometric
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: AppViewModel, onBack: () -> Unit, go: (String) -> Unit) {
    val prefs by app.preferences.collectAsStateWithLifecycle()
    val queue by app.queue.collectAsStateWithLifecycle()
    val update by app.update.collectAsStateWithLifecycle()
    val biometric = rememberBiometric { app.setPreferences { it.copy(biometric = true) } }
    var removing by remember { mutableStateOf(false) }
    Messages(app.messages)
    Page("Pengaturan", onBack) { pad ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(pad)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionTitle("Tampilan")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("SYSTEM" to "Sistem", "LIGHT" to "Terang", "DARK" to "Gelap")
                    .forEachIndexed { i, (k, v) ->
                        SegmentedButton(
                            prefs.theme == k,
                            { app.setPreferences { it.copy(theme = k) } },
                            SegmentedButtonDefaults.itemShape(i, 3),
                        ) {
                            Text(v)
                        }
                    }
            }
            Panel(padding = 0.dp) {
                SwitchEntry(
                    Icons.Rounded.Vibration,
                    "Getaran sentuhan",
                    "Getar pendek saat memilih dan mengirim",
                    prefs.haptics,
                ) { v ->
                    app.setPreferences { it.copy(haptics = v) }
                }
            }
            SectionTitle("Keamanan")
            Panel(padding = 0.dp) {
                SwitchEntry(
                    Icons.Rounded.Lock,
                    "Kunci aplikasi",
                    "Minta PIN saat dibuka atau setelah satu menit ditinggal",
                    prefs.appLock,
                ) { on ->
                    if (on) go(Routes.PIN) else removing = true
                }
                if (prefs.appLock) {
                    EntryLine()
                    SwitchEntry(
                        Icons.Rounded.Fingerprint,
                        "Buka dengan biometrik",
                        if (biometric == null) "Belum ada sidik jari atau wajah terdaftar di HP ini"
                        else "Sidik jari atau wajah sebagai pengganti PIN",
                        prefs.biometric && biometric != null,
                    ) { on ->
                        if (on) biometric?.invoke()
                        else app.setPreferences { it.copy(biometric = false) }
                    }
                    EntryLine()
                    Entry(Icons.Rounded.Password, "Ganti PIN", onClick = { go(Routes.PIN) })
                }
            }
            SectionTitle("Pengingat")
            Panel(padding = 0.dp) {
                SwitchEntry(
                    Icons.Rounded.NotificationsNone,
                    "Pengingat presensi",
                    "Notifikasi sebelum jam masuk dan saat jam pulang",
                    prefs.reminders,
                ) { v ->
                    app.setPreferences { it.copy(reminders = v) }
                }
                AnimatedVisibility(prefs.reminders) {
                    FilterRow(
                        listOf(5, 10, 15, 30, 45),
                        prefs.reminderMinutes,
                        { m -> app.setPreferences { it.copy(reminderMinutes = m) } },
                        Modifier.padding(start = 52.dp, end = 16.dp, bottom = 10.dp),
                    ) {
                        "$it menit"
                    }
                }
            }
            SectionTitle("Data dan perangkat")
            Panel(padding = 0.dp) {
                Entry(
                    Icons.Rounded.CloudUpload,
                    "Antrean kiriman",
                    if (queue.isEmpty()) "Semua data sudah terkirim"
                    else "${queue.size} kiriman belum terkirim",
                    { go(Routes.OUTBOX) },
                )
                EntryLine()
                Entry(
                    Icons.Rounded.Verified,
                    "Cek kesiapan presensi",
                    "Lokasi, kamera, jam, dan jaringan",
                    { go(Routes.READINESS) },
                )
            }
            SectionTitle("Aplikasi")
            Panel(padding = 0.dp) {
                if (app.config.selfUpdate) {
                    SwitchEntry(
                        Icons.Rounded.SystemUpdate,
                        "Periksa pembaruan otomatis",
                        "",
                        prefs.autoCheckUpdate,
                    ) { v ->
                        app.setPreferences { it.copy(autoCheckUpdate = v) }
                    }
                    EntryLine()
                    Entry(
                        Icons.Rounded.Refresh,
                        "Periksa sekarang",
                        updateText(update, app.config.versionName),
                        { app.checkUpdate() },
                    )
                } else
                    Entry(
                        Icons.Rounded.SystemUpdate,
                        "Buka Play Store",
                        "Versi ${app.config.versionName}",
                        { app.checkUpdate() },
                    )
                EntryLine()
                Entry(
                    Icons.Rounded.Info,
                    "Tentang aplikasi",
                    "Versi, privasi, dan izin yang dipakai",
                    { go(Routes.ABOUT) },
                )
            }
        }
    }
    if (removing)
        ConfirmDialog(
            "Matikan kunci aplikasi?",
            "Siapa pun yang memegang HP ini dapat membuka aplikasi tanpa PIN.",
            "Matikan",
            true,
            { removing = false },
        ) {
            app.disableLock()
        }
}

private fun updateText(u: UpdateState, version: String) =
    when (u) {
        UpdateState.Checking -> "Memeriksa rilis terbaru"
        UpdateState.UpToDate -> "Versi $version sudah terbaru"
        is UpdateState.Available -> "Versi ${u.release.version} tersedia"
        is UpdateState.Downloading -> "Mengunduh ${(u.progress * 100).toInt()}%"
        is UpdateState.Ready -> "Siap dipasang"
        is UpdateState.Failed -> u.message
        UpdateState.Idle -> "Versi $version"
    }
