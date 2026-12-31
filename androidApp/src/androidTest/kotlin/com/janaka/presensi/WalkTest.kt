package com.janaka.presensi

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.janaka.presensi.domain.LocalStore
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

/**
 * Membuka setiap layar seperti pengguna dan menyimpan gambarnya. Aplikasi berhenti berarti gagal.
 */
@RunWith(AndroidJUnit4::class)
class WalkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val dir = File(context.getExternalFilesDir(null), "layar").apply { mkdirs() }
    private val missing = mutableListOf<String>()
    private var n = 0

    private fun find(by: BySelector, wait: Long = 8_000): UiObject2? =
        device.wait(Until.findObject(by.pkg(context.packageName)), wait)

    private fun scrollTo(by: BySelector): UiObject2? {
        find(by, 1_500)?.let {
            return it
        }
        repeat(6) {
            device.swipe(
                device.displayWidth / 2,
                device.displayHeight * 2 / 3,
                device.displayWidth / 2,
                device.displayHeight / 4,
                30,
            )
            find(by, 700)?.let {
                return it
            }
        }
        return null
    }

    private fun shot(name: String) {
        Thread.sleep(900)
        device.takeScreenshot(File(dir, "%02d-%s.png".format(++n, name)))
    }

    private fun tap(text: String, name: String? = null): Boolean {
        val target =
            find(By.text(text), 2_000) ?: find(By.desc(text), 700) ?: scrollTo(By.text(text))
        if (target == null) {
            missing += text
            shot("HILANG-$text")
            return false
        }
        target.click()
        name?.let(::shot)
        return true
    }

    private fun back() {
        find(By.desc("Kembali"), 1_500)?.click() ?: device.pressBack()
        Thread.sleep(500)
    }

    /** Layar panjang difoto dua kali: atas dan bawah. */
    private fun open(menu: String, inside: () -> Unit = {}) {
        if (!tap(menu, menu)) return
        inside()
        back()
    }

    private fun down(name: String) {
        repeat(2) {
            device.swipe(
                device.displayWidth / 2,
                device.displayHeight * 3 / 4,
                device.displayWidth / 2,
                device.displayHeight / 5,
                25,
            )
        }
        shot("$name-bawah")
    }

    private fun walk() {
        shot("beranda")
        down("beranda")
        tap("Riwayat", "tab-riwayat")
        tap("Izin", "tab-izin")
        tap("Ajukan izin", "form-izin")
        tap("Tambah lampiran", "pilih-lampiran")
        device.pressBack()
        back()
        tap("Profil", "tab-profil")
        down("profil")
        tap("Beranda")
        repeat(3) { device.swipe(device.displayWidth / 2, 700, device.displayWidth / 2, 1_800, 15) }
        tap("Semua", "semua-menu")
        listOf("Aktivitas", "Jadwal", "Lokasi", "Cek kesiapan").forEach { open(it) }
        open("Kinerja") { down("kinerja") }
        open("Kegiatan") { tap("Catat kegiatan", "form-kegiatan").also { if (it) back() } }
        open("Rekap") { down("rekap") }
        open("Tahunan") { down("tahunan") }
        open("Statistik") { down("statistik") }
        listOf("Kartu pegawai", "Riwayat kepegawaian").forEach { open(it) }
        open("Kehadiran pegawai") { down("kehadiran") }
        open("Persetujuan") {
            listOf("Aktivitas", "Kegiatan", "Foto profil").forEach { tap(it, "setuju-$it") }
        }
        open("Daftar pegawai") {
            tap("Pegawai Contoh Dua", "pegawai")
            tap("Beri dispensasi", "dispensasi")
            device.pressBack()
            back()
        }
        open("Informasi") {
            tap("Apel pagi hari Senin", "baca-informasi")
            back()
        }
        listOf("Notifikasi", "Antrean kiriman", "Bantuan").forEach { open(it) }
        open("Pengaturan") { down("pengaturan") }
        open("Presensi")
        back()
    }

    @Test
    fun semuaLayarTerbuka() {
        val store = GlobalContext.get().get<LocalStore>()
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        find(By.text("Lanjut"))
        shot("pengenalan")
        while (find(By.text("Lanjut"), 1_500)?.click() != null) Thread.sleep(700)
        tap("Mulai")
        assertTrue("Layar masuk tidak terbuka", find(By.text("Masuk ke akun Anda"), 15_000) != null)
        shot("masuk")
        val fields = device.findObjects(By.clazz("android.widget.EditText"))
        fields[0].text = "contoh"
        fields[1].text = "contoh"
        shot("masuk-terisi")
        find(By.text("Masuk"))?.click()
        assertTrue("Beranda tidak terbuka", find(By.text("Beranda"), 20_000) != null)
        store.update { it.copy(theme = "LIGHT") }
        walk()
        store.update { it.copy(theme = "DARK") }
        walk()
        assertTrue("Tidak ditemukan: $missing", missing.isEmpty())
    }
}
