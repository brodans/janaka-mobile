package com.janaka.presensi

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.Stamp
import com.janaka.presensi.ui.stampTime
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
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

    /** Cache aksesibilitas bisa basi setelah layar digulir, jadi dikosongkan setiap mencari. */
    private fun find(by: BySelector, wait: Long = 8_000): UiObject2? {
        val until = SystemClock.uptimeMillis() + wait
        while (true) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.clearCache()
            device.findObject(by)?.let {
                return it
            }
            if (SystemClock.uptimeMillis() >= until) return null
            Thread.sleep(150)
        }
    }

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

    /** Selama animasi, objek bisa berganti di antara pencarian dan klik, jadi dicari ulang. */
    private fun click(search: () -> UiObject2?): Boolean {
        repeat(4) {
            try {
                val target = search() ?: return false
                target.click()
                return true
            } catch (_: StaleObjectException) {
                Thread.sleep(400)
            }
        }
        return false
    }

    /** Judul bisa bertulisan sama dengan tombol, jadi yang bisa ditekan didahulukan. */
    private fun button(text: String, wait: Long): UiObject2? {
        find(By.text(text), wait) ?: return find(By.desc(text), 300)
        val all = device.findObjects(By.text(text))
        return all.filter { it.isClickable || it.parent?.isClickable == true }
            .maxByOrNull { it.visibleCenter.y } ?: all.firstOrNull()
    }

    private fun tap(text: String, name: String? = null): Boolean {
        val done = click {
            button(text, 2_000)
                ?: scrollTo(By.text(text))?.let {
                    Thread.sleep(500)
                    button(text, 500)
                }
        }
        if (!done) {
            missing += text
            shot("HILANG-$text")
            return false
        }
        name?.let(::shot)
        return true
    }

    private fun toTop() {
        repeat(3) {
            device.swipe(
                device.displayWidth / 2,
                device.displayHeight * 2 / 5,
                device.displayWidth / 2,
                device.displayHeight * 4 / 5,
                12,
            )
        }
        Thread.sleep(400)
    }

    private fun launch(target: String) =
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.TARGET, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

    /**
     * Setiap menu dibuka dari Semua Menu, sehingga satu kegagalan tidak merusak yang berikutnya.
     */
    private fun allMenus() {
        if (find(By.text("Semua menu"), 1_500) == null) {
            launch("home")
            find(By.text("Beranda"), 5_000)
            toTop()
            // Tautan "Semua" pada Informasi berada di bawah, jadi diambil yang teratas.
            click {
                find(By.text("Semua"), 2_000)
                device.findObjects(By.text("Semua")).minByOrNull { it.visibleCenter.y }
            }
            find(By.text("Semua menu"), 3_000)
        }
        toTop()
    }

    private fun back() {
        if (!click { find(By.desc("Kembali"), 1_500) }) device.pressBack()
        Thread.sleep(500)
    }

    /** Layar panjang difoto dua kali: atas dan bawah. */
    private fun open(menu: String, inside: () -> Unit = {}) {
        allMenus()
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
        allMenus()
        shot("semua-menu")
        listOf("Aktivitas", "Jadwal", "Lokasi", "Cek kesiapan").forEach { open(it) }
        open("Kinerja") { down("kinerja") }
        open("Kegiatan") { tap("Catat kegiatan", "form-kegiatan").also { if (it) back() } }
        open("Rekap") { down("rekap") }
        open("Tahunan") { down("tahunan") }
        open("Statistik") { down("statistik") }
        listOf("Kartu pegawai", "Riwayat kepegawaian").forEach { open(it) }
        open("Kehadiran pegawai") { down("kehadiran") }
        open("Persetujuan") {
            // Setiap tab memuat jumlah yang menunggu.
            listOf("Aktivitas 1", "Kegiatan 1", "Foto profil 1").forEach { tap(it, "setuju-$it") }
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
        while (click { find(By.text("Lanjut"), 1_500) }) Thread.sleep(700)
        tap("Mulai")
        assertTrue("Layar masuk tidak terbuka", find(By.text("Masuk ke akun Anda"), 15_000) != null)
        shot("masuk")
        val fields = device.findObjects(By.clazz("android.widget.EditText"))
        fields[0].text = "contoh"
        fields[1].text = "contoh"
        shot("masuk-terisi")
        click { find(By.text("Masuk")) }
        assertTrue("Beranda tidak terbuka", find(By.text("Beranda"), 20_000) != null)
        val theme = InstrumentationRegistry.getArguments().getString("tema", "LIGHT")
        store.update { it.copy(theme = theme) }
        walk()
        assertTrue("Tidak ditemukan: $missing", missing.isEmpty())
    }

    /** Hasilnya dilihat sebagai gambar: foto presensi dan lampiran surat. */
    @Test
    fun watermarkTercetak() {
        val platform = GlobalContext.get().get<Platform>()
        val photo =
            Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888).apply {
                Canvas(this)
                    .drawPaint(
                        Paint().apply {
                            shader =
                                LinearGradient(
                                    0f,
                                    0f,
                                    1080f,
                                    1440f,
                                    Color.LTGRAY,
                                    Color.WHITE,
                                    Shader.TileMode.CLAMP,
                                )
                        }
                    )
            }
        val jpeg =
            ByteArrayOutputStream()
                .also { photo.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                .toByteArray()
        val time = stampTime(1_797_390_312_000)
        val place =
            "Jalan Merdeka Barat Nomor 12, Purwokerto Lor, Kecamatan Purwokerto Timur, Kabupaten Banyumas, Jawa Tengah 53114"
        listOf(false, true).forEach { below ->
            val out = runBlocking {
                platform.stamp(jpeg, Stamp("Pegawai Contoh Satu, S.Kom.", time, place, below))
            }
            assertTrue("Foto terlalu besar: ${out.size}", out.size < 700 * 1024)
            assertTrue(BitmapFactory.decodeByteArray(out, 0, out.size) != null)
            File(dir, if (below) "watermark-lampiran.jpg" else "watermark-presensi.jpg")
                .writeBytes(out)
        }
    }
}
