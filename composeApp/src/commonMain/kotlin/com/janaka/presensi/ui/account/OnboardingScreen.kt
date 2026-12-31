package com.janaka.presensi.ui.account

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.janaka.presensi.ui.AppPermission
import com.janaka.presensi.ui.SystemBars
import com.janaka.presensi.ui.components.LogoBadge
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.rememberPermissions
import com.janaka.presensi.ui.theme.Brand
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.launch

private class Slide(val icon: ImageVector, val title: String, val body: String)

private val SLIDES =
    listOf(
        Slide(
            Icons.Rounded.Face,
            "Presensi dengan wajah",
            "Ikuti petunjuk singkat seperti tersenyum lalu berkedip. Foto terambil sendiri dan diberi watermark waktu serta lokasi.",
        ),
        Slide(
            Icons.Rounded.LocationOn,
            "Di lokasi kerja",
            "Presensi diterima di dalam radius lokasi kerja Anda. Lokasi hanya dibaca saat layar presensi terbuka.",
        ),
        Slide(
            Icons.Rounded.CloudUpload,
            "Tetap bisa tanpa internet",
            "Data tersimpan di HP dan terkirim otomatis begitu tersambung, dengan jam pengambilan foto.",
        ),
        Slide(
            Icons.Rounded.Insights,
            "Pantau kinerja sendiri",
            "Lihat rekap, kedisiplinan, kegiatan kerja, dan perkiraan TPP kapan saja.",
        ),
    )

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    SystemBars(darkIcons = false)
    val pager = rememberPagerState { SLIDES.size }
    val scope = rememberCoroutineScope()
    val permissions =
        rememberPermissions(
            AppPermission.CAMERA,
            AppPermission.LOCATION,
            AppPermission.NOTIFICATIONS,
        )
    val last = pager.currentPage == SLIDES.lastIndex
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep)))
            .systemBarsPadding()
            .padding(bottom = 20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LogoBadge(44.dp, Modifier.padding(start = 12.dp))
            if (!last) TextButton(onDone) { Text("Lewati", color = Brand.GoldSoft) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val s = SLIDES[i]
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(180.dp)
                        .graphicsLayer {
                            // Ikon bergerak lebih lambat dari halaman, memberi kesan kedalaman.
                            val shift = (pager.currentPage - i) + pager.currentPageOffsetFraction
                            translationX = shift * 140.dp.toPx()
                            alpha = 1f - abs(shift).coerceIn(0f, 1f)
                        }
                        .clip(CircleShape)
                        .background(Color(0x1FFFFFFF))
                        .border(2.dp, Brand.Gold.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(s.icon, null, Modifier.size(84.dp), tint = Brand.Gold)
                }
                Text(
                    s.title,
                    Modifier.padding(top = 36.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    s.body,
                    Modifier.padding(top = 10.dp),
                    color = Brand.Cream,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = 24.dp).clearAndSetSemantics {
                contentDescription = "Halaman ${pager.currentPage + 1} dari ${SLIDES.size}"
            },
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(SLIDES.size) { i ->
                val width by animateDpAsState(if (pager.currentPage == i) 26.dp else 8.dp)
                Box(
                    Modifier.padding(horizontal = 4.dp)
                        .size(width, 8.dp)
                        .clip(CircleShape)
                        .background(if (pager.currentPage == i) Brand.Gold else Color(0x55FFFFFF))
                )
            }
        }
        Column(Modifier.padding(horizontal = 24.dp)) {
            when {
                !last ->
                    PrimaryButton(
                        "Lanjut",
                        { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                        gold = true,
                    )
                permissions.granted || permissions.permanentlyDenied ->
                    PrimaryButton("Mulai", onDone, gold = true)
                else -> {
                    PrimaryButton(
                        "Izinkan kamera, lokasi, dan notifikasi",
                        permissions.launch,
                        gold = true,
                    )
                    TextButton(onDone, Modifier.fillMaxWidth()) {
                        Text("Nanti saja", color = Brand.GoldSoft)
                    }
                }
            }
        }
    }
}
