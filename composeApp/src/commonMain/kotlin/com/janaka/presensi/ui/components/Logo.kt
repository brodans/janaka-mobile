package com.janaka.presensi.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_presensi
import org.jetbrains.compose.resources.painterResource

/** Lengkung luar bingkai emas pada logo. */
private val LOGO_SHAPE = RoundedCornerShape(24)

/** Logo resmi JANAKA Presensi dengan bingkai membulat. */
@Composable
fun LogoBadge(size: Dp, modifier: Modifier = Modifier) =
    Image(
        painterResource(Res.drawable.logo_presensi),
        "Logo JANAKA Presensi",
        modifier.size(size).shadow(size / 9, LOGO_SHAPE, clip = false, spotColor = Color.Black),
    )
