package com.janaka.presensi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage

/** Foto yang membuka penampil layar penuh saat ditekan. */
@Composable
fun Photo(
    url: String,
    label: String,
    modifier: Modifier = Modifier,
    ratio: Float = 3f / 4f,
    scale: ContentScale = ContentScale.Fit,
) {
    if (url.isBlank()) return
    var open by rememberSaveable(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = !failed) { open = true },
        contentAlignment = Alignment.Center,
    ) {
        if (failed)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Rounded.BrokenImage,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MutedText("Foto tidak dapat dimuat", Modifier.padding(top = 6.dp))
            }
        else
            AsyncImage(
                url,
                label,
                Modifier.fillMaxSize(),
                contentScale = scale,
                onError = { failed = true },
            )
    }
    if (open) PhotoViewer(url, label) { open = false }
}

/** Cubit untuk memperbesar, ketuk dua kali untuk memperbesar cepat. */
@Composable
fun PhotoViewer(url: String, label: String, onClose: () -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var area by remember { mutableStateOf(IntSize.Zero) }
        fun clamp(o: Offset): Offset {
            val x = area.width * (scale - 1) / 2
            val y = area.height * (scale - 1) / 2
            return Offset(o.x.coerceIn(-x, x), o.y.coerceIn(-y, y))
        }
        Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { area = it }) {
            AsyncImage(
                url,
                label,
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale = if (scale > 1f) 1f else 2.5f
                                offset = Offset.Zero
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            offset = clamp(offset + pan)
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentScale = ContentScale.Fit,
            )
            Row(
                Modifier.statusBarsPadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClose, Modifier.clip(CircleShape).background(Color(0x66000000))) {
                    Icon(Icons.Rounded.Close, "Tutup foto", tint = Color.White)
                }
                Text(
                    label,
                    Modifier.padding(start = 12.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
