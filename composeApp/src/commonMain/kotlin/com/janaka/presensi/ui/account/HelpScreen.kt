package com.janaka.presensi.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.Entry
import com.janaka.presensi.ui.components.EntryLine
import com.janaka.presensi.ui.components.GroupHeader
import com.janaka.presensi.ui.components.Motion
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.theme.Brand
import org.jetbrains.compose.resources.painterResource

private class Topic(val group: String, val question: String, val answer: String)

private val FAQ =
    listOf(
        Topic(
            "Presensi",
            "Mengapa presensi saya ditolak karena lokasi?",
            "Presensi hanya diterima di dalam radius lokasi kerja dengan akurasi GPS maksimal 100 m. Nyalakan lokasi presisi, pindah ke area terbuka, lalu tunggu beberapa detik.",
        ),
        Topic(
            "Presensi",
            "Lokasi palsu terdeteksi padahal saya tidak memakainya",
            "Hapus aplikasi fake GPS dan matikan pilihan aplikasi lokasi palsu di Opsi Pengembang. Tunggu 15 detik, lalu coba lagi.",
        ),
        Topic(
            "Presensi",
            "Foto tidak terambil otomatis",
            "Hadapkan wajah lurus di dalam bingkai dengan cahaya cukup, lalu kedipkan mata satu kali. Lepas masker dan kacamata gelap.",
        ),
        Topic(
            "Presensi",
            "Bagaimana kalau tidak ada internet?",
            "Presensi tetap bisa dilakukan. Data disimpan di HP dan dikirim otomatis saat online dengan jam pengambilan foto. Setelah HP dinyalakan ulang, aplikasi perlu terhubung internet sekali untuk mencocokkan waktu.",
        ),
        Topic(
            "Presensi",
            "Mengapa tidak bisa presensi pulang?",
            "Bila admin mewajibkan laporan aktivitas, catat aktivitas terakhir terlebih dahulu. Periksa juga jam buka presensi pulang di menu Jadwal.",
        ),
        Topic(
            "Kinerja",
            "Mengapa produktivitas saya masih nol?",
            "Hanya kegiatan dan aktivitas yang sudah disetujui yang dihitung. Lihat statusnya di menu Kegiatan.",
        ),
        Topic(
            "Kinerja",
            "Mengapa angka TPP berbeda dengan yang saya terima?",
            "Aplikasi menampilkan perkiraan dari data yang sudah masuk. Nilai resmi ditetapkan saat admin memposting laporan bulanan.",
        ),
        Topic(
            "Kinerja",
            "Kegiatan tidak bisa dicatat karena periode dikunci",
            "Admin sudah memposting bulan tersebut. Hubungi admin instansi bila ada kegiatan yang tertinggal.",
        ),
        Topic(
            "Izin",
            "Berapa lama izin saya diproses?",
            "Keputusan bergantung pada admin instansi. Anda mendapat notifikasi begitu statusnya berubah.",
        ),
        Topic(
            "Izin",
            "Bisakah saya membatalkan izin?",
            "Izin yang masih menunggu bisa dibatalkan dari halaman detailnya. Izin yang sudah disetujui hanya bisa diubah admin.",
        ),
        Topic(
            "Akun",
            "Saya ganti HP",
            "Satu akun hanya untuk satu HP. Minta admin mereset perangkat pada data pegawai, lalu masuk dari HP baru.",
        ),
        Topic(
            "Akun",
            "Lupa kata sandi",
            "Hubungi admin instansi untuk mendapatkan kata sandi baru.",
        ),
        Topic(
            "Akun",
            "Lupa PIN aplikasi",
            "Tekan Lupa PIN pada layar kunci. Anda akan keluar dari akun dan perlu masuk lagi dengan kata sandi.",
        ),
        Topic(
            "Akun",
            "Notifikasi pengingat tidak muncul",
            "Buka Cek kesiapan, lalu izinkan notifikasi dan matikan penghemat baterai untuk aplikasi ini.",
        ),
    )

@Composable
fun HelpScreen(onBack: () -> Unit, go: (String) -> Unit) =
    Page("Bantuan", onBack) { pad ->
        var open by rememberSaveable { mutableStateOf("") }
        var query by rememberSaveable { mutableStateOf("") }
        val rows = FAQ.filter {
            query.isBlank() || it.question.contains(query, true) || it.answer.contains(query, true)
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "cari") { SearchField(query, { query = it }, "Cari pertanyaan") }
            item(key = "cek") {
                Panel(padding = 0.dp) {
                    Entry(
                        Icons.Rounded.Verified,
                        "Cek kesiapan presensi",
                        "Periksa penyebab presensi gagal di HP ini",
                        { go(Routes.READINESS) },
                    )
                }
            }
            if (rows.isEmpty())
                item(key = "kosong") {
                    EmptyState(
                        Icons.AutoMirrored.Rounded.HelpOutline,
                        "Tidak ditemukan",
                        "Coba kata lain atau hubungi admin instansi.",
                    )
                }
            rows
                .groupBy { it.group }
                .forEach { (group, list) ->
                    item(key = group) { GroupHeader(group) }
                    items(list, key = { it.question }) { t ->
                        Question(t, open == t.question) {
                            open = if (open == t.question) "" else t.question
                        }
                    }
                }
        }
    }

@Composable
private fun Question(t: Topic, open: Boolean, onClick: () -> Unit) =
    Panel(onClick = onClick) {
        val turn by animateFloatAsState(if (open) 180f else 0f, tween(Motion.NORMAL))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.question, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(
                Icons.Rounded.ExpandMore,
                if (open) "Tutup" else "Buka",
                Modifier.graphicsLayer { rotationZ = turn },
            )
        }
        AnimatedVisibility(open) {
            MutedText(t.answer, Modifier.padding(top = 8.dp), MaterialTheme.typography.bodyMedium)
        }
    }

private val DATA_USE =
    listOf(
        Triple(
            Icons.Rounded.CameraAlt,
            "Kamera",
            "Mengambil foto presensi dan aktivitas. Wajah dikenali di HP hanya untuk memastikan kedipan, tidak dicocokkan dengan orang lain.",
        ),
        Triple(
            Icons.Rounded.LocationOn,
            "Lokasi",
            "Dibaca saat layar presensi, aktivitas, peta, atau pemeriksaan terbuka. Tidak ada pelacakan di latar belakang.",
        ),
        Triple(
            Icons.Rounded.PhoneAndroid,
            "Pengenal perangkat",
            "Mengikat satu akun ke satu HP agar presensi tidak dititipkan.",
        ),
        Triple(
            Icons.Rounded.Notifications,
            "Notifikasi",
            "Pengingat jam kerja, keputusan izin, dan pengumuman.",
        ),
    )

@Composable
fun AboutScreen(app: AppViewModel, onBack: () -> Unit) =
    Page("Tentang aplikasi", onBack) { pad ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(pad)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(Brand.Navy)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painterResource(Res.drawable.logo_janaka),
                    "Logo JANAKA",
                    Modifier.size(96.dp),
                )
                Text(
                    "JANAKA Presensi",
                    Modifier.padding(top = 12.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Jaringan Navigasi Absensi Kehadiran",
                    color = Brand.GoldSoft,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Versi ${app.config.versionName}",
                    Modifier.padding(top = 6.dp),
                    color = Brand.Cream,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            SectionTitle("Data yang dipakai")
            Panel(padding = 0.dp) {
                DATA_USE.forEachIndexed { i, (icon, title, body) ->
                    if (i > 0) EntryLine()
                    Entry(icon, title, body)
                }
            }
            MutedText(
                "Peta memakai data © kontributor OpenStreetMap. Foto disimpan di layanan penyimpanan instansi dan hanya dibuka oleh Anda dan admin."
            )
        }
    }
