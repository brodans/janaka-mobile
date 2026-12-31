package com.janaka.presensi.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Files
import com.janaka.presensi.ui.Attachment
import com.janaka.presensi.ui.rememberAttachmentPicker
import kotlin.time.Instant

@Composable
fun SearchField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value,
        onChange,
        modifier.fillMaxWidth(),
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty())
                IconButton({ onChange("") }) { Icon(Icons.Rounded.Close, "Kosongkan pencarian") }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
    )
}

/** Deret pilihan yang bisa digeser; [count] menambah jumlah di belakang nama. */
@Composable
fun <T> FilterRow(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    count: (T) -> Int? = { null },
    label: (T) -> String,
) {
    val haptics = LocalHaptics.current
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { o ->
            FilterChip(
                selected == o,
                {
                    haptics?.tick()
                    onSelect(o)
                },
                { Text(label(o) + (count(o)?.let { " $it" } ?: "")) },
                shape = CircleShape,
            )
        }
    }
}

/** Tab berbentuk pil dengan penanda yang bergeser. */
@Composable
fun PillTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
    ) {
        val width = maxWidth / labels.size
        val x by animateDpAsState(width * selected, spring(stiffness = Spring.StiffnessMediumLow))
        Box(
            Modifier.offset { IntOffset(x.roundToPx(), 0) }
                .width(width)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
        )
        Row {
            labels.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(
                        selected == i,
                        role = Role.Tab,
                    ) {
                        haptics?.tick()
                        onSelect(i)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        color =
                            if (selected == i) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerBox(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) =
    Panel(modifier, onClick, 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = MaterialTheme.typography.titleSmall)
            }
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, day: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    PickerBox(label, Clock.shortDate(day), Icons.Rounded.CalendarMonth, modifier) { open = true }
    if (!open) return
    // Pemilih tanggal Material bekerja dalam UTC.
    val picker =
        rememberDatePickerState(kotlin.time.Instant.parse("${day}T00:00:00Z").toEpochMilliseconds())
    DatePickerDialog(
        { open = false },
        {
            TextButton({
                picker.selectedDateMillis?.let {
                    onPick(kotlin.time.Instant.fromEpochMilliseconds(it).toString().take(10))
                }
                open = false
            }) {
                Text("Pilih")
            }
        },
        dismissButton = { TextButton({ open = false }) { Text("Batal") } },
    ) {
        DatePicker(picker)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(
    label: String,
    time: String,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    PickerBox(label, time, Icons.Rounded.Schedule, modifier) { open = true }
    if (!open) return
    val minutes = Clock.toMinutes(time) ?: 480
    val picker = rememberTimePickerState(minutes / 60, minutes % 60, true)
    AlertDialog(
        { open = false },
        {
            TextButton({
                onPick(Clock.fromMinutes(picker.hour * 60 + picker.minute))
                open = false
            }) {
                Text("Pilih")
            }
        },
        dismissButton = { TextButton({ open = false }) { Text("Batal") } },
        title = { Text(label) },
        text = { TimePicker(picker) },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    danger: Boolean = false,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
) =
    AlertDialog(
        onClose,
        {
            TextButton({
                onClose()
                onConfirm()
            }) {
                Text(
                    confirm,
                    color =
                        if (danger) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onClose) { Text("Batal") } },
        title = { Text(title) },
        text = { Text(body) },
    )

@Composable
fun FormDialog(
    title: String,
    busy: Boolean,
    onSave: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) =
    AlertDialog(
        onClose,
        { TextButton(onSave, enabled = !busy) { Text("Simpan") } },
        dismissButton = { TextButton(onClose, enabled = !busy) { Text("Batal") } },
        title = { Text(title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } },
    )

/** Kata sandi dengan tombol lihat, dipakai di semua formulir kata sandi. */
@Composable
fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value,
        onChange,
        modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        shape = MaterialTheme.shapes.medium,
        visualTransformation =
            if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = hint?.let { { Text(it) } },
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (visible) "Sembunyikan kata sandi" else "Tampilkan kata sandi",
                )
            }
        },
    )
}

/** Foto dari kamera atau galeri, maupun dokumen PDF. */
@Composable
fun AttachmentField(attachment: Attachment?, onPicked: (Attachment) -> Unit, onClear: () -> Unit) {
    val picker = rememberAttachmentPicker(onPicked)
    var choosing by rememberSaveable { mutableStateOf(false) }
    val line = MaterialTheme.colorScheme.outline
    if (attachment == null)
        Column(
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = "Tambah lampiran") { choosing = true }
                .drawBehind {
                    drawRoundRect(
                        line,
                        style =
                            Stroke(
                                1.5.dp.toPx(),
                                pathEffect =
                                    PathEffect.dashPathEffect(
                                        floatArrayOf(6.dp.toPx(), 5.dp.toPx())
                                    ),
                            ),
                        cornerRadius = CornerRadius(16.dp.toPx()),
                    )
                }
                .padding(vertical = 20.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Rounded.UploadFile,
                null,
                Modifier.size(30.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                "Tambah lampiran",
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            MutedText("Foto atau PDF, maksimal ${Files.size(Files.MAX_PDF.toLong())}")
        }
    else
        Panel(onClick = { choosing = true }, padding = 10.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    attachment.cover,
                    null,
                    Modifier.size(60.dp, 76.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        attachment.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MutedText(
                        (if (attachment.isPdf) "PDF, ${attachment.pages} halaman" else "Foto") +
                            " · ${Files.size(attachment.bytes.size.toLong())}"
                    )
                    MutedText("Ketuk untuk mengganti")
                }
                IconButton(onClear) { Icon(Icons.Rounded.Close, "Hapus lampiran") }
            }
        }
    if (choosing)
        Sheet({ choosing = false }) {
            fun pick(action: () -> Unit) = {
                choosing = false
                action()
            }
            Text("Tambah lampiran", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Entry(Icons.Rounded.CameraAlt, "Ambil foto", "Memakai kamera HP", pick(picker.camera))
            EntryLine()
            Entry(
                Icons.Rounded.PhotoLibrary,
                "Pilih dari galeri",
                "Foto diperkecil otomatis",
                pick(picker.gallery),
            )
            EntryLine()
            Entry(
                Icons.Rounded.PictureAsPdf,
                "Pilih berkas",
                "PDF, JPG, atau PNG",
                pick(picker.document),
            )
        }
}
