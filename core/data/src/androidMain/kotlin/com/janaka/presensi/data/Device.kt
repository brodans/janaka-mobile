package com.janaka.presensi.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.provider.Settings
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.janaka.presensi.domain.DeviceGuard
import com.janaka.presensi.domain.DeviceReport
import com.janaka.presensi.domain.TrustedClock
import java.io.File
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class DeviceGuardImpl(private val context: Context) : DeviceGuard {
    /** Tetap sama walau aplikasi dipasang ulang; berubah hanya bila HP direset pabrik. */
    @get:SuppressLint("HardwareIds")
    override val deviceId: String by lazy {
        "AND-" + Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }

    override val deviceLabel: String =
        "${Build.MANUFACTURER.replaceFirstChar(Char::uppercase)} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"

    override fun inspect(): DeviceReport {
        val global = { key: String -> Settings.Global.getInt(context.contentResolver, key, 0) == 1 }
        val codes = buildList {
            if (isRooted()) add("ROOT")
            if (Debug.isDebuggerConnected()) add("DEBUGGER")
            if (global(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)) add("DEV_OPTIONS")
            if (global(Settings.Global.ADB_ENABLED)) add("ADB")
        }
        return DeviceReport(isEmulator(), codes)
    }

    private fun isEmulator(): Boolean =
        Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.HARDWARE in setOf("goldfish", "ranchu", "vbox86", "ttVM_x86") ||
            Build.PRODUCT.startsWith("sdk_gphone") ||
            Build.PRODUCT in setOf("google_sdk", "sdk", "sdk_x86", "vbox86p") ||
            Build.MODEL.contains("Android SDK built for") ||
            Build.MANUFACTURER.contains("Genymotion")

    private fun isRooted(): Boolean =
        Build.TAGS?.contains("test-keys") == true ||
            listOf(
                    "/system/bin/su",
                    "/system/xbin/su",
                    "/sbin/su",
                    "/su/bin/su",
                    "/system/app/Superuser.apk",
                    "/data/adb/magisk",
                )
                .any { runCatching { File(it).exists() }.getOrDefault(false) }
}

/**
 * Jam yang tidak terpengaruh setelan waktu HP: waktu server ditambah `elapsedRealtime`. Selisihnya
 * disimpan bersama nomor boot, sehingga tetap berlaku saat offline.
 */
class ServerClock(private val context: Context, private val firebase: Firebase) : TrustedClock {
    private val prefs = context.getSharedPreferences("janaka_clock", Context.MODE_PRIVATE)

    private fun boot() =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    override fun elapsedMillis() = SystemClock.elapsedRealtime()

    override fun nowMillis(): Long? {
        if (prefs.getInt("boot", -2) != boot()) return null
        return prefs.getLong("offset", 0L) + elapsedMillis()
    }

    override suspend fun sync(): Boolean = runCatching {
        val uid = firebase.auth.currentUser?.uid ?: return false
        val ref = firebase.db.collection("_time_sync").document(uid)
        withTimeoutOrNull(15_000) {
            val before = elapsedMillis()
            // Transaksi langsung ke server dan gagal saat offline, tidak ikut antrean lokal.
            firebase.db
                .runTransaction {
                    it.set(ref, mapOf("t" to FieldValue.serverTimestamp()))
                    null
                }
                .await()
            val after = elapsedMillis()
            val server =
                ref.get(Source.SERVER).await().getTimestamp("t") ?: return@withTimeoutOrNull false
            prefs
                .edit()
                .putLong("offset", server.toDate().time - (before + after) / 2)
                .putInt("boot", boot())
                .apply()
            true
        } ?: false
    }
        .getOrDefault(false)
}
