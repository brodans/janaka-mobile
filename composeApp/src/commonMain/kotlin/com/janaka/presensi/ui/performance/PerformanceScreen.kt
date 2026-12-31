package com.janaka.presensi.ui.performance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Discipline
import com.janaka.presensi.domain.Money
import com.janaka.presensi.domain.Tpp
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.Bar
import com.janaka.presensi.ui.components.BarChart
import com.janaka.presensi.ui.components.Meter
import com.janaka.presensi.ui.components.MeterRow
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MonthPicker
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.Sheet
import com.janaka.presensi.ui.components.SkeletonBox
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.theme.Brand
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PerformanceScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: PerformanceViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var explain by rememberSaveable { mutableStateOf(false) }
    Page(
        "Kinerja dan TPP",
        onBack,
        actions = {
            IconButton({ explain = true }) { Icon(Icons.Rounded.Info, "Cara menghitung") }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val s = state?.takeIf { it.month == month }
            MonthPicker(month, s == null || month < s.today.take(7), vm::move)
            if (s == null) {
                repeat(4) { SkeletonBox(Modifier.fillMaxWidth().height(140.dp)) }
                return@Column
            }
            Score(s, Modifier.reveal(0))
            if (s.locked)
                Banner(
                    "Periode sudah dikunci",
                    "Data bulan ini sudah diposting admin dan tidak dapat diubah lagi.",
                    Tone.INFO,
                    Icons.Rounded.Lock,
                )
            if (!s.rules.tariff.isComplete)
                Banner(
                    "Tarif potongan belum lengkap",
                    "Admin belum mengisi tarif keterlambatan atau alpa, sehingga nilai disiplin bisa terlihat lebih tinggi.",
                    Tone.WARNING,
                    Icons.Rounded.ReportProblem,
                )
            DisciplineCard(s.result.discipline, Modifier.reveal(1))
            ProductivityCard(s, Modifier.reveal(2)) { go(Routes.TASKS) }
            TppCard(s.result.tpp, Modifier.reveal(3))
            MutedText(
                "Perkiraan dari data yang sudah masuk. Nilai resmi ditetapkan saat admin memposting laporan."
            )
        }
    }
    if (explain) Explanation { explain = false }
}

@Composable
private fun Score(s: PerformanceState, modifier: Modifier) =
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep)))
            .padding(20.dp)
    ) {
        Text("Nilai kinerja", color = Brand.Cream, style = MaterialTheme.typography.bodyMedium)
        Text(
            Money.percent(s.result.total),
            color = Color.White,
            style = MaterialTheme.typography.displaySmall,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Part("Disiplin", "bobot 40%", s.result.discipline.total, Modifier.weight(1f))
            Part("Produktivitas", "bobot 60%", s.result.productivity.percent, Modifier.weight(1f))
        }
    }

@Composable
private fun Part(title: String, weight: String, value: Double, modifier: Modifier) =
    Column(modifier) {
        Text(
            Money.percent(value),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Meter(
            (value / 100).toFloat(),
            Modifier.padding(vertical = 6.dp),
            Brand.Gold,
            track = Brand.Track,
        )
        Text(title, color = Color.White, style = MaterialTheme.typography.labelMedium)
        Text(weight, color = Brand.Cream, style = MaterialTheme.typography.labelSmall)
    }

@Composable
private fun DisciplineCard(d: Discipline, modifier: Modifier) =
    Panel(modifier) {
        Text("Disiplin", style = MaterialTheme.typography.titleMedium)
        MeterRow(
            "Kehadiran (maks 80)",
            Money.percent(d.attendance),
            (d.attendance / 80).toFloat(),
            LocalStatusColors.current.series,
        )
        MeterRow(
            "SKP (maks 20)",
            Money.percent(d.skpPart),
            (d.skpPart / 20).toFloat(),
            LocalStatusColors.current.series,
        )
        val cuts =
            listOf(
                    "Terlambat" to d.late,
                    "Pulang cepat atau tanpa pulang" to d.early,
                    "Tanpa keterangan" to d.absent,
                    "Izin dan penugasan" to d.leave,
                    "Cuti" to d.annualLeave,
                )
                .filter { it.second > 0 }
        HorizontalDivider(
            Modifier.padding(vertical = 10.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        if (cuts.isEmpty())
            MutedText(
                "Tidak ada potongan kehadiran bulan ini.",
                style = MaterialTheme.typography.bodyMedium,
            )
        cuts.forEach { (label, v) ->
            Amount(label, "−${Money.percent(v)}", MaterialTheme.colorScheme.error)
        }
        Amount("Nilai SKP", if (d.skp > 0) Money.percent(d.skp) else "Belum diisi admin")
        if (d.penalty > 0)
            Amount(
                "Hukuman disiplin",
                "−${Money.percent(d.penalty)}",
                MaterialTheme.colorScheme.error,
            )
    }

@Composable
private fun Amount(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    strong: Boolean = false,
) =
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            label,
            Modifier.weight(1f),
            style =
                if (strong) MaterialTheme.typography.titleSmall
                else MaterialTheme.typography.bodyMedium,
        )
        Text(
            value,
            style =
                if (strong) MaterialTheme.typography.titleMedium
                else MaterialTheme.typography.titleSmall,
            color = color,
        )
    }

@Composable
private fun ProductivityCard(s: PerformanceState, modifier: Modifier, onTasks: () -> Unit) =
    Panel(modifier) {
        val p = s.result.productivity
        SectionTitle("Produktivitas", "Kegiatan", onTasks)
        Row {
            Metric(Clock.duration(p.minutes), "Waktu kerja diakui", Modifier.weight(1f))
            Metric(Clock.duration(p.target), "Target berjalan", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        val bars =
            remember(p, s.today) {
                p.days
                    .filter { it.day <= s.today && it.target > 0 }
                    .map { d ->
                        Bar(
                            d.day.takeLast(2).trimStart('0'),
                            d.minutes / 60f,
                            detail =
                                "${Clock.shortDate(d.day)}: ${Clock.duration(d.minutes)} dari ${Clock.duration(d.target)}",
                        )
                    }
            }
        if (bars.isEmpty()) MutedText("Belum ada hari kerja yang berjalan.")
        else
            BarChart(
                bars,
                hint = "Jam kerja diakui per hari. Garis putus: target",
                target = p.days.filter { it.target > 0 }.maxOf { it.target } / 60f,
            )
        val waiting = s.tasks.count { it.status == "PENDING" }
        if (waiting > 0)
            MutedText(
                "$waiting kegiatan menunggu verifikasi dan belum dihitung.",
                Modifier.padding(top = 8.dp),
            )
    }

@Composable
private fun TppCard(t: Tpp?, modifier: Modifier) =
    Panel(modifier) {
        var visible by rememberSaveable { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Perkiraan TPP", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (t != null)
                IconButton({ visible = !visible }) {
                    Icon(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        if (visible) "Sembunyikan nominal" else "Tampilkan nominal",
                    )
                }
        }
        if (t == null) {
            MutedText(
                "Besaran TPP untuk jabatan dan kelas Anda belum diatur admin.",
                style = MaterialTheme.typography.bodyMedium,
            )
            return@Panel
        }
        fun rp(v: Long) = if (visible) Money.rupiah(v) else "Rp•••••••"
        Text(rp(t.net), style = MaterialTheme.typography.headlineMedium)
        MutedText("Diterima setelah potongan", Modifier.padding(bottom = 8.dp))
        AnimatedVisibility(visible) {
            Column {
                Amount("Beban kerja (${Money.percent(t.percent)})", rp(t.workload))
                Amount("Prestasi kerja (${Money.percent(t.percent)})", rp(t.achievement))
                Amount("Pajak ${Money.percent(t.taxPercent)}", "−" + rp(t.tax))
                Amount("IWP", "−" + rp(t.iwp))
                Amount("BPJS", "−" + rp(t.bpjs))
                HorizontalDivider(
                    Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Amount("Besaran penuh", rp(t.maximum.workload + t.maximum.achievement))
            }
        }
    }

@Composable
private fun Explanation(onClose: () -> Unit) =
    Sheet(onClose) {
        Text("Cara menghitung", style = MaterialTheme.typography.titleLarge)
        listOf(
                "Disiplin (40%)" to
                    "Kehadiran berbobot 80 dikurangi potongan terlambat, pulang cepat, alpa, izin, dan cuti sesuai tarif admin. Sisanya 20 dari nilai SKP dikurangi hukuman disiplin.",
                "Produktivitas (60%)" to
                    "Lama kegiatan yang sudah disetujui dibagi waktu kerja efektif hari yang sudah berjalan. Kegiatan yang tumpang tindih dihitung sekali.",
                "TPP" to
                    "Besaran beban dan prestasi kerja dikali nilai kinerja, lalu dikurangi pajak, IWP, dan BPJS.",
            )
            .forEach { (title, body) ->
                Text(
                    title,
                    Modifier.padding(top = 14.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                MutedText(body, Modifier.padding(top = 2.dp), MaterialTheme.typography.bodyMedium)
            }
    }
