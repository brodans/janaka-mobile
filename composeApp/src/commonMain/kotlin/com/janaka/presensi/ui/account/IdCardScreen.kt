package com.janaka.presensi.ui.account

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.QrCode
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.theme.Brand
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun IdCardScreen(onBack: () -> Unit) {
    val vm: ProfileViewModel = koinViewModel()
    val profile by vm.profile.collectAsStateWithLifecycle()
    var flipped by rememberSaveable { mutableStateOf(false) }
    val turn by
        animateFloatAsState(if (flipped) 180f else 0f, tween(550, easing = FastOutSlowInEasing))
    Page("Kartu pegawai", onBack) { pad ->
        val p = profile ?: return@Page SkeletonList(Modifier.padding(pad), rows = 1, header = true)
        Column(
            Modifier.fillMaxSize().padding(pad).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(0.63f, matchHeightConstraintsFirst = false)
                    .weight(1f, fill = false)
                    .graphicsLayer {
                        rotationY = turn
                        cameraDistance = 14f * density
                    }
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(
                        Brush.linearGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep))
                    )
                    .clickable(onClickLabel = "Balik kartu") { flipped = !flipped }
            ) {
                Image(
                    painterResource(Res.drawable.logo_janaka),
                    null,
                    Modifier.align(Alignment.BottomEnd)
                        .offset(60.dp, 40.dp)
                        .size(260.dp)
                        .graphicsLayer { alpha = 0.08f },
                )
                if (turn <= 90f) Front(p)
                else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { Back(p) }
            }
            MutedText(
                "Ketuk kartu untuk ${if (flipped) "melihat identitas" else "menampilkan kode QR"}",
                Modifier.padding(top = 20.dp),
                MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Front(p: Profile) =
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(Res.drawable.logo_janaka), null, Modifier.size(44.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(
                    "KARTU PEGAWAI",
                    color = Brand.Gold,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    p.instansiName,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Avatar(p.displayName, p.photoUrl, 132.dp, Modifier.border(3.dp, Brand.Gold, CircleShape))
        Text(
            p.fullName,
            Modifier.padding(top = 20.dp),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            p.employeeNumber,
            Modifier.padding(top = 4.dp),
            color = Brand.GoldSoft,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.weight(1f))
        Text(
            p.jabatan,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            p.unitKerja,
            color = Brand.Cream,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

@Composable
private fun Back(p: Profile) =
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val qr =
            remember(p.employeeNumber) {
                p.employeeNumber.takeIf { it.isNotBlank() }?.let(QrCode::encode)
            }
        if (qr != null) QrView(qr, "Kode QR NIP ${p.employeeNumber}", Modifier.fillMaxWidth())
        else Text("NIP belum diisi admin", color = Color.White)
        Text(
            p.employeeNumber,
            Modifier.padding(top = 18.dp),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "Kode ini hanya memuat NIP. Kartu ini penanda identitas, bukan bukti presensi.",
            Modifier.padding(top = 8.dp),
            color = Brand.Cream,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }

/** QR selalu gelap di atas putih dengan tepi kosong empat modul, supaya mudah dipindai. */
@Composable
private fun QrView(qr: QrCode, label: String, modifier: Modifier) =
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(Color.White)
            .semantics { contentDescription = label }
    ) {
        val cell = size.width / (qr.size + 8)
        for (y in 0 until qr.size) for (x in 0 until qr.size) {
            // Lebih besar sedikit dari satu modul agar tidak ada garis tipis di antaranya.
            if (qr[x, y])
                drawRect(
                    Color.Black,
                    Offset((x + 4) * cell, (y + 4) * cell),
                    Size(cell + 0.6f, cell + 0.6f),
                )
        }
    }
