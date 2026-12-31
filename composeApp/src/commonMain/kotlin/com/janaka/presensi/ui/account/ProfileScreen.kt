package com.janaka.presensi.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.Entry
import com.janaka.presensi.ui.components.EntryLine
import com.janaka.presensi.ui.components.FormDialog
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.PasswordField
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.rememberImagePicker
import com.janaka.presensi.ui.theme.Brand
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ProfileScreen(app: AppViewModel, bottom: @Composable () -> Unit, go: (String) -> Unit) {
    val vm: ProfileViewModel = koinViewModel()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val photoStatus by vm.photoStatus.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val queue by app.queue.collectAsStateWithLifecycle()
    val pick = rememberImagePicker(vm::submitPhoto)
    var dialog by remember { mutableStateOf("") }
    Messages(vm.messages)
    Page(
        "Profil",
        bottom = bottom,
        actions = {
            IconButton({ go(Routes.SETTINGS) }) { Icon(Icons.Rounded.Settings, "Pengaturan") }
        },
    ) { pad ->
        val p = profile ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(pad)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(p, photoStatus, busy, pick) { go(Routes.ID_CARD) }
            Panel(Modifier.reveal(1), padding = 0.dp) {
                Entry(
                    Icons.Rounded.Badge,
                    "Kartu pegawai",
                    "Identitas digital dengan kode QR",
                    { go(Routes.ID_CARD) },
                )
                EntryLine()
                Entry(
                    Icons.Rounded.AccountTree,
                    "Riwayat kepegawaian",
                    "Unit kerja, PLT, dan jam kerja",
                    { go(Routes.CAREER) },
                )
                EntryLine()
                Entry(
                    Icons.Rounded.Insights,
                    "Statistik presensi",
                    "Pola jam masuk dan ketepatan waktu",
                    { go(Routes.STATISTICS) },
                )
            }
            Panel(Modifier.reveal(2)) {
                Text(
                    "Data kepegawaian",
                    Modifier.padding(bottom = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                InfoRow("Jabatan", p.jabatan)
                InfoRow("Unit kerja", p.unitKerja)
                InfoRow("Instansi", p.instansiName)
                InfoRow("Golongan", p.golonganName)
                InfoRow("Status", p.statusPegawaiName)
            }
            Panel(Modifier.reveal(3)) {
                Text(
                    "Kontak dan rekening",
                    Modifier.padding(bottom = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                InfoRow("Nomor HP", p.phone)
                InfoRow("Email", p.emailKontak)
                InfoRow("Rekening", masked(p.rekening))
                InfoRow("NPWP", masked(p.npwp))
                MutedText(
                    "Data yang keliru diperbaiki oleh admin instansi.",
                    Modifier.padding(top = 6.dp),
                )
            }
            Panel(Modifier.reveal(4), padding = 0.dp) {
                Entry(
                    Icons.Rounded.PhoneAndroid,
                    "Perangkat terikat",
                    p.boundDeviceLabel,
                    trailing = {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            "Terikat",
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    },
                )
                EntryLine()
                Entry(Icons.Rounded.Email, "Ubah email kontak", onClick = { dialog = "email" })
                EntryLine()
                Entry(Icons.Rounded.Lock, "Ganti kata sandi", onClick = { dialog = "password" })
                EntryLine()
                Entry(
                    Icons.AutoMirrored.Rounded.HelpOutline,
                    "Bantuan",
                    onClick = { go(Routes.HELP) },
                )
            }
            OutlinedButton(
                { dialog = "logout" },
                Modifier.fillMaxWidth().height(50.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                Text("Keluar", Modifier.padding(start = 8.dp))
            }
        }
        when (dialog) {
            "email" ->
                EmailDialog(p.emailKontak, busy, { vm.changeEmail(it) { dialog = "" } }) {
                    dialog = ""
                }
            "password" ->
                PasswordDialog(busy, { a, b, c -> vm.changePassword(a, b, c) { dialog = "" } }) {
                    dialog = ""
                }
            "logout" ->
                ConfirmDialog(
                    "Keluar dari akun?",
                    if (queue.isEmpty()) "HP ini tetap terikat ke akun Anda."
                    else
                        "Ada ${queue.size} kiriman di antrean. Kiriman baru terkirim setelah Anda masuk lagi.",
                    "Keluar",
                    true,
                    { dialog = "" },
                ) {
                    app.logout()
                }
        }
    }
}

/** Hanya empat angka terakhir yang ditampilkan. */
private fun masked(value: String) = if (value.length <= 4) value else "•••• ${value.takeLast(4)}"

@Composable
private fun Header(
    p: Profile,
    photoStatus: String?,
    busy: Boolean,
    onPhoto: () -> Unit,
    onCard: () -> Unit,
) =
    Column(
        Modifier.reveal(0)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep)))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Avatar(p.displayName, p.photoUrl, 96.dp)
            Box(
                Modifier.size(40.dp)
                    .clip(CircleShape)
                    .background(Brand.Gold)
                    .clickable(enabled = !busy, onClick = onPhoto),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PhotoCamera,
                    "Ganti foto profil",
                    Modifier.size(18.dp),
                    tint = Brand.NavyDeep,
                )
            }
        }
        Text(
            p.fullName,
            Modifier.padding(top = 12.dp),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(p.employeeNumber, color = Brand.Cream, style = MaterialTheme.typography.bodyMedium)
        if (photoStatus == "PENDING")
            Box(Modifier.padding(top = 8.dp)) {
                Pill("Foto baru menunggu persetujuan", Tone.WARNING, Icons.Rounded.HourglassTop)
            }
        TextButton(onCard) {
            Icon(Icons.Rounded.QrCode2, null, Modifier.size(18.dp), tint = Brand.Gold)
            Text("Tampilkan kartu", Modifier.padding(start = 8.dp), color = Brand.Gold)
        }
    }

@Composable
private fun EmailDialog(
    current: String,
    busy: Boolean,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(current) }
    FormDialog("Email kontak", busy, { onSave(email) }, onClose) {
        OutlinedTextField(
            email,
            { email = it },
            singleLine = true,
            label = { Text("Alamat email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
    }
}

@Composable
private fun PasswordDialog(
    busy: Boolean,
    onSave: (String, String, String) -> Unit,
    onClose: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    FormDialog("Ganti kata sandi", busy, { onSave(current, new, repeated) }, onClose) {
        PasswordField(current, { current = it }, "Kata sandi saat ini")
        PasswordField(new, { new = it }, "Kata sandi baru")
        PasswordChecks(new)
        PasswordField(repeated, { repeated = it }, "Ulangi kata sandi baru")
    }
}

@Composable
private fun PasswordChecks(value: String) =
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
                "Minimal 8 karakter" to (value.length >= 8),
                "Ada huruf besar" to value.any { it.isUpperCase() },
                "Ada angka" to value.any { it.isDigit() },
                "Ada simbol" to value.any { !it.isLetterOrDigit() && !it.isWhitespace() },
            )
            .forEach { (label, ok) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        if (ok) "Terpenuhi" else "Belum terpenuhi",
                        Modifier.size(16.dp),
                        tint =
                            if (ok) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.outline,
                    )
                    MutedText(label, Modifier.padding(start = 8.dp))
                }
            }
    }
