package com.janaka.presensi.data

import android.content.Context
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Files
import com.janaka.presensi.domain.OutboxItem
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.PunchMode
import com.janaka.presensi.domain.SendResult
import com.janaka.presensi.domain.UserError
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class OutboxRepositoryImpl(
    context: Context,
    private val firebase: Firebase,
    private val uploader: Uploader,
    private val onQueued: () -> Unit,
) : OutboxRepository {
    private val dir = File(context.filesDir, "outbox").apply { mkdirs() }
    private val index = File(dir, "index.json")
    private val sending = Mutex()

    override val items =
        MutableStateFlow(
            runCatching { json.decodeFromString<List<OutboxItem>>(index.readText()) }
                .getOrDefault(emptyList())
        )

    @Synchronized
    private fun change(block: (List<OutboxItem>) -> List<OutboxItem>) {
        items.update(block)
        // Tulis lalu ganti nama, supaya berkas tidak rusak bila proses mati di tengah jalan.
        val tmp = File(dir, "index.tmp")
        tmp.writeText(json.encodeToString(items.value))
        check(tmp.renameTo(index)) { "Penyimpanan penuh" }
    }

    override suspend fun submit(profile: Profile, payload: Payload, photo: ByteArray?): SendResult =
        withContext(Dispatchers.IO) {
            if (
                payload is Payload.Punch &&
                    items.value.any {
                        it.uid == profile.uid &&
                            it.rejection == null &&
                            it.payload.sameSlot(payload)
                    }
            ) {
                throw UserError("Presensi ini sudah ada di antrean.")
            }
            val id = UUID.randomUUID().toString()
            val file = photo?.let {
                File(dir, if (Files.isPdf(it)) "$id.pdf" else "$id.jpg")
                    .apply { writeBytes(it) }
                    .name
            }
            // Kiriman lama yang ditolak untuk slot yang sama digantikan.
            change { list ->
                list.filterNot {
                    it.uid == profile.uid && it.rejection != null && it.payload.sameSlot(payload)
                } +
                    OutboxItem(
                        id,
                        profile.uid,
                        profile.displayName,
                        profile.employeeNumber,
                        payload,
                        file,
                    )
            }
            flush()
            val left = items.value.firstOrNull { it.id == id } ?: return@withContext SendResult.SENT
            left.rejection?.let {
                discard(id)
                throw UserError(it)
            }
            onQueued()
            SendResult.QUEUED
        }

    private fun Payload.sameSlot(o: Payload) =
        this is Payload.Punch && o is Payload.Punch && mode == o.mode && recordDate == o.recordDate

    override suspend fun flush() =
        withContext(Dispatchers.IO) {
            sending.withLock {
                val uid = firebase.auth.currentUser?.uid ?: return@withLock
                for (item in items.value.filter { it.uid == uid && it.rejection == null }) {
                    try {
                        send(item)
                        remove(item.id)
                    } catch (e: CancellationException) {
                        if (e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                        break
                    } catch (e: Exception) {
                        val reason =
                            when {
                                e is UserError -> e.message
                                e.isDenied ->
                                    "Ditolak server. Data tidak sesuai aturan atau periode sudah dikunci."
                                else -> null
                            } ?: break // Gangguan jaringan: sisanya menunggu agar urutan tetap
                        // terjaga.
                        change { list ->
                            list.map { if (it.id == item.id) it.copy(rejection = reason) else it }
                        }
                    }
                }
            }
        }

    private suspend fun send(queued: OutboxItem) {
        var item = queued
        val file = item.photoFile?.let { File(dir, it) }
        if (item.photoUrl.isBlank() && file != null) {
            if (!file.exists())
                throw UserError("Berkas lampiran hilang dari HP. Ulangi pengiriman.")
            val url =
                withTimeout(90_000) {
                    uploader.upload(
                        file.readBytes(),
                        item.payload.folder(),
                        item.payload is Payload.Leave,
                    )
                }
            item = item.copy(photoUrl = url)
            change { list -> list.map { if (it.id == item.id) item else it } }
        }
        val (ref, data) = document(item)
        val update = (item.payload as? Payload.Punch)?.mode == PunchMode.OUT
        try {
            withTimeout(30_000) {
                // Transaksi tanpa baca langsung ke server; tidak menumpuk di antrean Firestore.
                firebase.db
                    .runTransaction {
                        if (update) it.update(ref, data) else it.set(ref, data)
                        null
                    }
                    .await()
            }
        } catch (e: Exception) {
            // Percobaan sebelumnya mungkin sudah tersimpan walau jawabannya tidak sampai.
            val settled =
                e.isDenied ||
                    e is com.google.firebase.firestore.FirebaseFirestoreException &&
                        e.code ==
                            com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND
            if (!settled) throw e
            if (alreadySaved(ref, item.payload)) return
            if (!e.isDenied) throw UserError("Presensi masuk hari ini tidak ditemukan di server.")
            throw e
        }
    }

    private suspend fun alreadySaved(ref: DocumentReference, payload: Payload): Boolean {
        val doc =
            try {
                withTimeout(20_000) { ref.get(Source.SERVER).await() }
            } catch (e: Exception) {
                if (e.isDenied) return false
                throw e
            }
        if (!doc.exists()) return false
        return when (payload) {
            is Payload.Punch ->
                doc.str(if (payload.mode == PunchMode.IN) "checkInAt" else "checkOutAt") ==
                    Clock.iso(payload.atMillis)
            else -> true
        }
    }

    private fun Payload.folder() =
        when (this) {
            is Payload.Punch -> "janaka_attendance"
            is Payload.Report -> "janaka_activity"
            is Payload.Leave -> "janaka/izin"
            is Payload.Task -> "janaka_tukin"
        }

    /** Kunci mengikuti `validPunchFields` dan daftar beku presensi pulang pada firestore.rules. */
    private fun document(item: OutboxItem): Pair<DocumentReference, Map<String, Any?>> {
        val db = firebase.db
        val now = FieldValue.serverTimestamp()
        val who =
            mapOf(
                "userId" to item.uid,
                "userName" to item.userName,
                "employeeNumber" to item.employeeNumber,
            )
        return when (val p = item.payload) {
            is Payload.Punch -> {
                val ref = db.collection("attendance").document("${item.uid}_${p.recordDate}")
                val side = if (p.mode == PunchMode.IN) "checkIn" else "checkOut"
                val punch =
                    mapOf(
                        "${side}Time" to Clock.hhmm(p.atMillis),
                        "${side}At" to Clock.iso(p.atMillis),
                        "${side}PhotoUrl" to item.photoUrl,
                        "${side}Address" to p.address,
                        "${side}Lat" to p.fix.latitude,
                        "${side}Lng" to p.fix.longitude,
                        "${side}DistanceMeters" to p.distance,
                        "${side}ZoneRadiusMeters" to p.zone.radiusMeters,
                        "${side}AccuracyMeters" to p.fix.accuracyMeters,
                        "${side}DeviceId" to p.deviceId,
                        "status" to p.status,
                        "updatedAt" to now,
                    )
                ref to
                    if (p.mode == PunchMode.OUT) punch + ("checkOutLivenessVerified" to true)
                    else
                        punch +
                            who +
                            mapOf(
                                "recordDate" to p.recordDate,
                                "zoneId" to p.zone.id,
                                "zoneName" to p.zone.name,
                                "shiftId" to p.shiftId,
                                "shiftName" to p.shiftName,
                                "livenessVerified" to true,
                                "deviceIntegrityFlagged" to p.integrity.isNotBlank(),
                                "deviceIntegrityCodes" to p.integrity.take(200),
                                "createdAt" to now,
                            )
            }
            is Payload.Report ->
                db.collection("activity_logs").document(item.id) to
                    who +
                        mapOf(
                            "actorUid" to item.uid,
                            "recordDate" to p.recordDate,
                            "activityAt" to Clock.iso(p.atMillis),
                            "activityTime" to Clock.hhmm(p.atMillis),
                            "note" to p.note,
                            "photoUrl" to item.photoUrl,
                            "lat" to p.fix?.latitude,
                            "lng" to p.fix?.longitude,
                            "accuracyMeters" to p.fix?.accuracyMeters,
                            "address" to p.address,
                            "attendanceId" to "${item.uid}_${p.recordDate}",
                            "createdAt" to now,
                            "updatedAt" to now,
                        )
            is Payload.Task ->
                db.collection("tukin").document(item.id) to
                    who +
                        mapOf(
                            "tanggal" to p.recordDate,
                            "jenis" to p.kind,
                            "tugas" to p.title,
                            "keterangan" to p.note,
                            "noSurat" to p.letterNumber,
                            "tglMulai" to p.start,
                            "tglSelesai" to p.end,
                            "lampiran" to item.photoUrl,
                            "status" to "PENDING",
                            "createdAt" to now,
                            "updatedAt" to now,
                        )
            is Payload.Leave ->
                db.collection("permissions").document(item.id) to
                    who +
                        mapOf(
                            "permissionTypeId" to p.typeId,
                            "permissionTypeName" to p.typeName,
                            "startDate" to p.startDate,
                            "endDate" to p.endDate,
                            "dayCount" to p.dayCount,
                            "reason" to p.reason,
                            "attachmentUrl" to item.photoUrl,
                            "status" to "PENDING",
                            "createdAt" to now,
                            "updatedAt" to now,
                        )
        }
    }

    private fun remove(id: String) {
        items.value.firstOrNull { it.id == id }?.photoFile?.let { File(dir, it).delete() }
        change { list -> list.filterNot { it.id == id } }
    }

    override suspend fun retry(id: String) {
        withContext(Dispatchers.IO) {
            change { list -> list.map { if (it.id == id) it.copy(rejection = null) else it } }
        }
        flush()
    }

    override suspend fun discard(id: String) = withContext(Dispatchers.IO) { remove(id) }
}
