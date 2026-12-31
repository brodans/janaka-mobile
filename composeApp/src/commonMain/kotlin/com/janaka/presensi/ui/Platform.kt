package com.janaka.presensi.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.domain.Profile

/** Teks yang dicetak permanen pada foto. */
data class Stamp(
    val title: String,
    val name: String,
    val nip: String,
    val time: String,
    val date: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val detail: String,
)

/** Kemampuan sistem yang dibutuhkan layar bersama. */
interface Platform {
    suspend fun stamp(jpeg: ByteArray, stamp: Stamp): ByteArray

    fun openUrl(url: String)

    fun openAppSettings()

    fun openLocationSettings()

    fun openNotificationSettings()

    fun openBatterySettings()

    fun openDateSettings()

    fun openMap(latitude: Double, longitude: Double)

    /** Membagikan teks sebagai berkas bernama [name]. */
    suspend fun shareText(name: String, mime: String, content: String)

    fun deviceStatus(): DeviceStatus

    suspend fun shareRecap(profile: Profile, month: String, recap: MonthRecap)
}

/** Keadaan HP yang memengaruhi presensi, dibaca saat layar pemeriksaan dibuka. */
data class DeviceStatus(
    val model: String,
    val system: String,
    val online: Boolean,
    val automaticTime: Boolean,
    val notifications: Boolean,
    val batteryUnrestricted: Boolean,
    val freeMegabytes: Long,
)

enum class FaceHint(val text: String) {
    NONE("Posisikan wajah di dalam bingkai"),
    MANY("Pastikan hanya satu wajah"),
    CLOSER("Dekatkan wajah ke kamera"),
    CENTER("Geser wajah ke tengah bingkai"),
    STRAIGHT("Hadapkan wajah lurus ke kamera"),
    BLINK("Kedipkan mata untuk mengambil foto"),
    CAPTURING("Tahan sebentar"),
}

enum class AppPermission {
    CAMERA,
    LOCATION,
    NOTIFICATIONS,
}

class PermissionRequest(
    val granted: Boolean,
    val permanentlyDenied: Boolean,
    val launch: () -> Unit,
)

/**
 * Pada mode selfie foto diambil otomatis setelah kedipan, selama [enabled]. Pada mode biasa foto
 * diambil setiap [shutter] bertambah.
 */
@Composable
expect fun CameraPane(
    selfie: Boolean,
    enabled: Boolean,
    shutter: Int,
    onHint: (FaceHint) -> Unit,
    onPhoto: (ByteArray) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier,
)

@Composable expect fun rememberPermissions(vararg permissions: AppPermission): PermissionRequest

/** Mengembalikan peluncur galeri; hasilnya JPEG yang sudah diperkecil. */
@Composable expect fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit

@Composable expect fun SystemBars(darkIcons: Boolean)

/** Pemindai sidik jari atau wajah; null bila HP tidak mendukung atau belum mendaftarkannya. */
@Composable expect fun rememberBiometric(onSuccess: () -> Unit): (() -> Unit)?
