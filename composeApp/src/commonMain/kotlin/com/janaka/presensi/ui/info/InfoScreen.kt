package com.janaka.presensi.ui.info

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.janaka.presensi.domain.BlockKind
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.RichBlock
import com.janaka.presensi.domain.RichSpan
import com.janaka.presensi.domain.RichText
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.theme.Brand
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.number
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private val KINDS = listOf("SEMUA" to "Semua", "PENGUMUMAN" to "Pengumuman", "PANDUAN" to "Panduan")

@Composable
private fun Tags(i: Info) =
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (i.sematkan) Pill("Disematkan", Tone.INFO, Icons.Rounded.PushPin)
        Pill(if (i.jenis == "PANDUAN") "Panduan" else "Pengumuman", Tone.NEUTRAL)
        if (i.prioritas == "MENDESAK") Pill("Mendesak", Tone.ERROR)
        if (i.prioritas == "PENTING") Pill("Penting", Tone.WARNING)
    }

@Composable
fun InfoScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: InfoViewModel = koinViewModel()
    val infos by vm.infos.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(KINDS.first().first) }
    var query by rememberSaveable { mutableStateOf("") }
    Page("Informasi", onBack) { pad ->
        val all = infos ?: return@Page SkeletonList(Modifier.padding(pad))
        val texts = remember(all) { all.associate { it.id to RichText.plain(it.isi) } }
        val rows = all.filter {
            (kind == KINDS.first().first || it.jenis == kind) &&
                (query.isBlank() ||
                    it.judul.contains(query, true) ||
                    texts.getValue(it.id).contains(query, true))
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "cari") {
                SearchField(query, { query = it }, "Cari pengumuman atau panduan")
            }
            item(key = "saring") {
                FilterRow(
                    KINDS.map { it.first },
                    kind,
                    { kind = it },
                    count = { k -> all.count { k == KINDS.first().first || it.jenis == k } },
                ) { k ->
                    KINDS.first { it.first == k }.second
                }
            }
            if (rows.isEmpty())
                item(key = "kosong") {
                    EmptyState(
                        Icons.Rounded.Campaign,
                        "Tidak ada informasi",
                        "Pengumuman dan panduan dari admin tampil di sini.",
                    )
                }
            items(rows, key = { it.id }) { i ->
                Panel(Modifier.animateItem(), { go(Routes.info(i.id)) }) {
                    Tags(i)
                    Text(
                        i.judul,
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    MutedText(
                        texts.getValue(i.id).replace('\n', ' '),
                        Modifier.padding(top = 2.dp),
                        MaterialTheme.typography.bodyMedium,
                        3,
                    )
                    if (i.updatedAtMillis > 0)
                        MutedText(
                            Clock.shortDate(Clock.dayKey(i.updatedAtMillis)),
                            Modifier.padding(top = 8.dp),
                            MaterialTheme.typography.labelSmall,
                        )
                }
            }
        }
    }
}

@Composable
fun InfoReaderScreen(id: String, onBack: () -> Unit) {
    val vm: InfoViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val infos by vm.infos.collectAsStateWithLifecycle()
    Page("Informasi", onBack) { pad ->
        val all = infos ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        val i =
            all.firstOrNull { it.id == id }
                ?: return@Page EmptyState(
                    Icons.Rounded.Campaign,
                    "Informasi sudah tidak tayang",
                    "Admin menarik atau mengakhiri masa tayangnya.",
                    Modifier.padding(pad),
                )
        val blocks = remember(i.isi) { RichText.parse(i.isi) }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Tags(i) }
            item { Text(i.judul, style = MaterialTheme.typography.headlineSmall) }
            if (i.updatedAtMillis > 0)
                item { MutedText("Diperbarui ${Clock.longDate(Clock.dayKey(i.updatedAtMillis))}") }
            items(blocks) { RichBlockView(it, platform::openUrl) }
            if (i.tautan.isNotEmpty()) item { SectionTitle("Lampiran") }
            items(i.tautan) { url -> LinkCard(url) { platform.openUrl(url) } }
        }
    }
}

@Composable
private fun RichBlockView(b: RichBlock, open: (String) -> Unit) {
    val type = MaterialTheme.typography
    val text = rich(b.spans, open)
    when (b.kind) {
        BlockKind.HEADING -> Text(text, Modifier.padding(top = 8.dp), style = type.titleLarge)
        BlockKind.SUBHEADING -> Text(text, Modifier.padding(top = 6.dp), style = type.titleMedium)
        BlockKind.PARAGRAPH -> Text(text, style = type.bodyLarge)
        BlockKind.BULLET,
        BlockKind.NUMBER ->
            Row {
                Text(
                    if (b.kind == BlockKind.BULLET) "•" else "${b.number}.",
                    Modifier.width(28.dp),
                    style = type.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(text, Modifier.weight(1f), style = type.bodyLarge)
            }
        BlockKind.QUOTE ->
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(4.dp).fillMaxHeight().clip(CircleShape).background(Brand.Gold))
                Text(
                    text,
                    Modifier.padding(start = 14.dp),
                    style = type.bodyLarge,
                    fontStyle = FontStyle.Italic,
                )
            }
    }
}

@Composable
private fun rich(spans: List<RichSpan>, open: (String) -> Unit): AnnotatedString {
    val link = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        spans.forEach { s ->
            val style =
                SpanStyle(
                    fontWeight = if (s.bold) FontWeight.Bold else null,
                    fontStyle = if (s.italic) FontStyle.Italic else null,
                    textDecoration = if (s.underline) TextDecoration.Underline else null,
                )
            val url = s.link
            if (url == null) withStyle(style) { append(s.text) }
            else
                withLink(
                    LinkAnnotation.Clickable(
                        url,
                        TextLinkStyles(
                            style.copy(color = link, textDecoration = TextDecoration.Underline)
                        ),
                    ) {
                        open(url)
                    }
                ) {
                    append(s.text)
                }
        }
    }
}

@Composable
private fun LinkCard(url: String, onOpen: () -> Unit) {
    val video = RichText.youtubeId(url)
    Panel(onClick = onOpen, padding = 0.dp) {
        if (video != null)
            Box(contentAlignment = Alignment.Center) {
                AsyncImage(
                    "https://i.ytimg.com/vi/$video/hqdefault.jpg",
                    null,
                    Modifier.fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(Color(0xB3000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(32.dp), tint = Color.White)
                }
            }
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (video != null) Icons.Rounded.SmartDisplay else Icons.Rounded.Link,
                null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                RichText.linkLabel(url),
                Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
