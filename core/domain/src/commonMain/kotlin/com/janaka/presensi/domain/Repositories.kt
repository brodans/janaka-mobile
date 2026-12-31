package com.janaka.presensi.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Kesalahan dengan pesan yang siap ditampilkan ke pengguna. */
class UserError(message: String) : Exception(message)

data class AppConfig(
    val versionName: String,
    val firebaseApiKey: String,
    val firebaseAppId: String,
    val firebaseProjectId: String,
    val firebaseSenderId: String,
    val cloudName: String,
    val uploadPreset: String,
    val leavePreset: String,
    /** Kosong pada versi Play Store. */
    val updateRepo: String,
) {
    val selfUpdate: Boolean
        get() = updateRepo.isNotBlank()
}

sealed interface Session {
    data object Loading : Session

    data class SignedOut(val reason: String? = null) : Session

    data class Active(val profile: Profile) : Session
}

interface AuthRepository {
    val session: StateFlow<Session>

    suspend fun login(username: String, password: String)

    suspend fun logout()

    suspend fun changePassword(current: String, new: String)

    suspend fun updateContactEmail(email: String)

    /** Foto profil menunggu persetujuan Admin. */
    suspend fun submitProfilePhoto(jpeg: ByteArray)

    fun pendingPhotoStatus(): Flow<String?>
}

/** Data baca milik pegawai yang sedang masuk; tersedia juga saat offline dari cache. */
interface WorkRepository {
    fun settings(): Flow<AppSettings>

    fun zone(): Flow<Zone?>

    fun schedule(): Flow<ScheduleData>

    /** Kunci `recordDate`, termasuk presensi yang masih di antrean. */
    fun attendance(from: String, to: String): Flow<Map<String, Attendance>>

    fun activities(from: String, to: String): Flow<List<Activity>>

    fun permissions(): Flow<List<Permission>>

    fun permissionTypes(): Flow<List<PermissionType>>

    fun exemptions(): Flow<List<DayExemption>>

    fun infos(): Flow<List<Info>>

    fun greeting(): Flow<String?>

    suspend fun cancelPermission(id: String)
}

@Serializable
sealed interface Payload {
    @Serializable
    data class Punch(
        val mode: PunchMode,
        val recordDate: String,
        val atMillis: Long,
        val fix: Fix,
        val address: String,
        val distance: Double,
        val zone: Zone,
        val shiftId: String,
        val shiftName: String,
        val status: String,
        val deviceId: String,
        val integrity: String,
    ) : Payload

    @Serializable
    data class Report(
        val recordDate: String,
        val atMillis: Long,
        val note: String,
        val fix: Fix?,
        val address: String,
    ) : Payload

    @Serializable
    data class Task(
        val recordDate: String,
        val kind: String,
        val title: String,
        val note: String,
        val letterNumber: String,
        /** Waktu setempat `yyyy-MM-ddTHH:mm`, sama dengan isian Admin. */
        val start: String,
        val end: String,
    ) : Payload

    @Serializable
    data class Leave(
        val typeId: String,
        val typeName: String,
        val startDate: String,
        val endDate: String,
        val dayCount: Int,
        val reason: String,
    ) : Payload
}

@Serializable
data class OutboxItem(
    val id: String,
    val uid: String,
    val userName: String,
    val employeeNumber: String,
    val payload: Payload,
    val photoFile: String? = null,
    val photoUrl: String = "",
    /** Terisi bila server menolak; item tidak dicoba lagi sampai pengguna memintanya. */
    val rejection: String? = null,
)

enum class SendResult {
    SENT,
    QUEUED,
}

/** Semua kiriman ditulis ke antrean dulu, sehingga tidak hilang bila aplikasi tertutup. */
interface OutboxRepository {
    val items: StateFlow<List<OutboxItem>>

    suspend fun submit(profile: Profile, payload: Payload, photo: ByteArray?): SendResult

    suspend fun flush()

    suspend fun retry(id: String)

    suspend fun discard(id: String)
}

enum class NetworkKind(val label: String) {
    NONE("Tidak ada internet"),
    WIFI("Wi-Fi"),
    CELLULAR("Data seluler"),
    OTHER("Internet lain"),
}

/** [metered] berarti pemakaiannya mengurangi kuota. */
data class NetworkState(val kind: NetworkKind, val metered: Boolean) {
    val online: Boolean
        get() = kind != NetworkKind.NONE
}

interface NetworkMonitor {
    val state: StateFlow<NetworkState>
}

interface TrustedClock {
    /** Waktu server; null bila belum pernah sinkron sejak HP dinyalakan. */
    fun nowMillis(): Long?

    fun elapsedMillis(): Long

    suspend fun sync(): Boolean
}

interface LocationSource {
    fun hasPermission(): Boolean

    fun isEnabled(): Boolean

    fun fixes(): Flow<Fix>

    suspend fun address(latitude: Double, longitude: Double): String
}

data class DeviceReport(val isEmulator: Boolean, val codes: List<String>)

interface DeviceGuard {
    val deviceId: String
    val deviceLabel: String

    fun inspect(): DeviceReport
}

data class Release(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
)

sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object UpToDate : UpdateState

    data class Available(val release: Release) : UpdateState

    data class Downloading(val release: Release, val progress: Float) : UpdateState

    data class Ready(val release: Release, val path: String) : UpdateState

    data class Failed(val message: String, val release: Release? = null) : UpdateState
}

interface UpdateRepository {
    val state: StateFlow<UpdateState>

    suspend fun check()

    suspend fun download()

    fun canInstall(): Boolean

    fun openInstallPermission()

    fun install()
}

@Serializable
data class Preferences(
    val theme: String = "SYSTEM",
    val reminders: Boolean = true,
    val reminderMinutes: Int = 15,
    val autoCheckUpdate: Boolean = true,
    val onboarded: Boolean = false,
    val appLock: Boolean = false,
    val biometric: Boolean = false,
    val haptics: Boolean = true,
)

@Serializable
data class Notice(
    val id: String,
    val title: String,
    val body: String,
    val atMillis: Long,
    val read: Boolean = false,
)

interface LocalStore {
    val preferences: StateFlow<Preferences>

    fun update(change: (Preferences) -> Preferences)

    val notices: StateFlow<List<Notice>>

    fun addNotice(notice: Notice)

    fun markNoticesRead()

    fun removeNotice(id: String)

    fun clearNotices()

    /** PIN disimpan sebagai turunan PBKDF2, bukan angka aslinya. */
    fun setPin(pin: String?)

    fun checkPin(pin: String): PinResult
}

sealed interface PinResult {
    data object Correct : PinResult

    data class Wrong(val left: Int) : PinResult

    data class Locked(val seconds: Int) : PinResult
}

/** Data kinerja, disiplin, dan kepegawaian milik pegawai yang sedang masuk. */
interface PerformanceRepository {
    fun tasks(from: String, to: String): Flow<List<WorkTask>>

    fun rules(year: Int): Flow<PerformanceRules>

    fun duties(): Flow<List<Duty>>

    fun careers(): Flow<List<CareerEntry>>

    fun lockedMonths(): Flow<Set<String>>
}

/** Pekerjaan Admin di HP. Semua tulisan tetap diperiksa firestore.rules. */
interface TeamRepository {
    fun members(): Flow<List<Member>>

    fun day(day: String): Flow<TeamDay>

    fun leaveRequests(): Flow<List<Permission>>

    fun activityReviews(from: String, to: String): Flow<List<Activity>>

    fun taskReviews(from: String, to: String): Flow<List<WorkTask>>

    fun photoRequests(): Flow<List<PhotoRequest>>

    suspend fun reviewLeave(item: Permission, status: ReviewStatus)

    suspend fun reviewActivity(item: Activity, status: ReviewStatus)

    suspend fun reviewTask(item: WorkTask, status: ReviewStatus)

    suspend fun reviewPhoto(item: PhotoRequest, approve: Boolean)

    suspend fun resetDevice(member: Member)

    suspend fun setActive(member: Member, active: Boolean)

    suspend fun addDispensation(member: Member, day: String, kind: Int, note: String)
}
