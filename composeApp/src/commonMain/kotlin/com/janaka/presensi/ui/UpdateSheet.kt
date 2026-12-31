package com.janaka.presensi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Files
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.components.label
import kotlin.math.max
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(app: AppViewModel) {
    val state by app.update.collectAsStateWithLifecycle()
    val dismissed by app.updateDismissed.collectAsStateWithLifecycle()
    val release =
        when (val s = state) {
            is UpdateState.Available -> s.release
            is UpdateState.Downloading -> s.release
            is UpdateState.Ready -> s.release
            is UpdateState.Failed -> s.release
            else -> null
        }
    if (release == null || dismissed) return
    val network by app.network.collectAsStateWithLifecycle()
    ModalBottomSheet(
        { app.updateDismissed.value = true },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("JANAKA ${release.version}", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Versi Anda ${app.config.versionName}" +
                    if (release.sizeBytes > 0) " · unduhan ${release.sizeBytes / 1_048_576} MB"
                    else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (release.notes.isNotBlank())
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    Text(release.notes, style = MaterialTheme.typography.bodyMedium)
                }
            if (network.metered && state is UpdateState.Available)
                Banner(
                    "Memakai ${network.kind.label}",
                    "Unduhan ${Files.size(release.sizeBytes)} akan mengurangi kuota.",
                    Tone.WARNING,
                    network.kind.icon(),
                )
            when (val s = state) {
                is UpdateState.Downloading -> {
                    LinearProgressIndicator({ s.progress }, Modifier.fillMaxWidth())
                    Text(
                        "Mengunduh ${(s.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                is UpdateState.Ready ->
                    PrimaryButton(
                        "Pasang sekarang",
                        app::installUpdate,
                        icon = Icons.Rounded.SystemUpdate,
                    )
                is UpdateState.Failed -> {
                    Banner("Pembaruan gagal", s.message, Tone.ERROR, Icons.Rounded.ErrorOutline)
                    PrimaryButton("Unduh ulang", app::downloadUpdate)
                }
                else ->
                    PrimaryButton(
                        "Unduh dan pasang",
                        app::downloadUpdate,
                        icon = Icons.Rounded.SystemUpdate,
                    )
            }
        }
    }
}
