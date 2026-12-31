package com.janaka.presensi.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.DeviceGuard
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.Validation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class AuthRepositoryImpl(
    private val firebase: Firebase,
    private val guard: DeviceGuard,
    private val clock: TrustedClock,
    private val uploader: Uploader,
    private val scope: CoroutineScope,
) : AuthRepository {
    override val session = MutableStateFlow<Session>(Session.Loading)
    private val users = firebase.db.collection("users")
    private var watcher: Job? = null

    init {
        val uid = firebase.auth.currentUser?.uid
        if (uid == null) session.value = Session.SignedOut() else watch(uid)
    }

    override suspend fun login(username: String, password: String) {
        Validation.login(username, password)?.let { throw UserError(it) }
        val uid = translate {
            firebase.auth
                .signInWithEmailAndPassword(Validation.email(username), password)
                .await()
                .user!!
                .uid
        }
        try {
            // Harus dari server: ikatan perangkat tidak boleh dinilai dari cache.
            val doc =
                translate {
                    withTimeoutOrNull(20_000) { users.document(uid).get(Source.SERVER).await() }
                } ?: throw UserError("Server tidak merespons. Coba lagi.")
            denial(doc)?.let { throw UserError(it) }
            if (doc.str("boundDeviceId").isBlank()) bind(uid)
        } catch (e: Exception) {
            firebase.auth.signOut()
            throw e
        }
        clock.sync()
        watch(uid)
    }

    private fun denial(doc: DocumentSnapshot): String? {
        val bound = doc.str("boundDeviceId")
        val channels = doc.str("jenisUser")
        return when {
            !doc.exists() -> "Akun belum terdaftar sebagai pegawai. Hubungi admin."
            !doc.notFalse("isActive") -> "Akun dinonaktifkan. Hubungi admin."
            channels.isNotBlank() && !channels.contains("android", ignoreCase = true) ->
                "Akun ini hanya untuk dashboard web."
            bound.isNotBlank() && bound != guard.deviceId ->
                "Akun ini terikat ke HP lain (${doc.str("boundDeviceLabel").ifBlank { "tidak dikenal" }}). Minta admin mereset perangkat."
            else -> null
        }
    }

    private suspend fun bind(uid: String) {
        val data =
            mapOf(
                "boundDeviceId" to guard.deviceId,
                "boundDeviceLabel" to guard.deviceLabel,
                "boundAt" to FieldValue.serverTimestamp(),
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        val ok = runCatching {
            withTimeoutOrNull(20_000) {
                firebase.db
                    .runTransaction {
                        it.update(users.document(uid), data)
                        null
                    }
                    .await()
                true
            }
        }
            .getOrNull()
        if (ok != true)
            throw UserError("HP ini gagal diikat ke akun. Periksa koneksi, lalu masuk lagi.")
    }

    /** Admin yang menonaktifkan akun atau mereset perangkat langsung mengakhiri sesi ini. */
    private fun watch(uid: String) {
        watcher?.cancel()
        watcher = scope.launch {
            users.document(uid).snapshots().collect { doc ->
                val fresh = !doc.metadata.isFromCache && !doc.metadata.hasPendingWrites()
                if (!doc.exists() && !fresh) return@collect
                val reason =
                    denial(doc)
                        ?: "Perangkat direset admin. Masuk lagi untuk mengikat HP ini."
                            .takeIf { fresh && doc.str("boundDeviceId").isBlank() }
                if (reason != null) end(reason) else session.value = Session.Active(doc.toProfile())
            }
        }
    }

    private fun end(reason: String?) {
        firebase.auth.signOut()
        session.value = Session.SignedOut(reason)
        watcher?.cancel()
    }

    override suspend fun logout() = end(null)

    override suspend fun changePassword(current: String, new: String) {
        val user = firebase.auth.currentUser ?: throw UserError("Sesi berakhir. Masuk lagi.")
        translate("Kata sandi saat ini salah.") {
            user
                .reauthenticate(EmailAuthProvider.getCredential(user.email.orEmpty(), current))
                .await()
        }
        translate { user.updatePassword(new).await() }
    }

    private fun uid() =
        firebase.auth.currentUser?.uid ?: throw UserError("Sesi berakhir. Masuk lagi.")

    override suspend fun updateContactEmail(email: String) {
        val ref = users.document(uid())
        translate {
            firebase.db
                .runTransaction {
                    it.update(
                        ref,
                        mapOf(
                            "emailKontak" to email.trim(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    null
                }
                .await()
        }
    }

    override suspend fun submitProfilePhoto(jpeg: ByteArray) {
        val uid = uid()
        translate {
            val url = uploader.upload(jpeg, "janaka_profile")
            val data =
                mapOf(
                    "userId" to uid,
                    "url" to url,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            firebase.db
                .runTransaction {
                    it.set(firebase.db.collection("pegawai_foto").document(uid), data)
                    null
                }
                .await()
        }
    }

    override fun pendingPhotoStatus(): Flow<String?> =
        firebase.db.collection("pegawai_foto").document(uid()).snapshots().map {
            it.str("status").ifBlank { null }
        }

    private suspend fun <T> translate(
        wrongPassword: String = "Username atau kata sandi salah.",
        block: suspend () -> T,
    ): T =
        try {
            block()
        } catch (e: UserError) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw UserError(
                when {
                    e is FirebaseAuthInvalidUserException && e.errorCode == "ERROR_USER_DISABLED" ->
                        "Akun dinonaktifkan. Hubungi admin."
                    e is FirebaseAuthInvalidCredentialsException ||
                        e is FirebaseAuthInvalidUserException -> wrongPassword
                    e is FirebaseTooManyRequestsException ->
                        "Terlalu banyak percobaan. Coba lagi beberapa menit."
                    e is FirebaseNetworkException || e is java.io.IOException ->
                        "Tidak ada koneksi internet."
                    e.isDenied -> "Akses ditolak server. Hubungi admin."
                    else -> "Permintaan gagal. Periksa koneksi, lalu coba lagi."
                }
            )
        }
}

internal fun DocumentSnapshot.toProfile() =
    Profile(
        uid = id,
        displayName = str("displayName"),
        employeeNumber = str("employeeNumber"),
        email = str("email"),
        role = str("role"),
        jabatan = str("jabatan"),
        unitKerja = str("unitKerja"),
        instansiName = str("instansiName"),
        kodeInstansi = str("kodeInstansi"),
        golonganName = str("golonganName"),
        statusPegawaiName = str("statusPegawaiName"),
        phone = str("noHp", "phone"),
        emailKontak = str("emailKontak"),
        photoUrl = str("photoUrl"),
        zoneId = str("zoneId"),
        shiftId = str("shiftId"),
        idRoleJamKerja = str("idRoleJamKerja"),
        isActive = notFalse("isActive"),
        boundDeviceId = str("boundDeviceId"),
        boundDeviceLabel = str("boundDeviceLabel"),
        gelarDepan = str("gelarDepan"),
        gelarBelakang = str("gelarBelakang"),
        kodeUnor = str("kodeUnor"),
        idJabatan = str("idJabatan"),
        idKelasJabatan = str("idKelasJabatan"),
        kodeGolongan = str("kodeGolonganAkhir"),
        npwp = str("npwp"),
        rekening = str("norekening"),
    )
