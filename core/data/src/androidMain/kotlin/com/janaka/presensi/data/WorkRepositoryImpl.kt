@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.janaka.presensi.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.ActivityConfig
import com.janaka.presensi.domain.AppSettings
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayExemption
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.OutboxItem
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.Performance
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.PermissionType
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.PunchMode
import com.janaka.presensi.domain.RosterType
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.Shift
import com.janaka.presensi.domain.TeamBoard
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.Zone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await

class WorkRepositoryImpl(
    private val firebase: Firebase,
    private val auth: AuthRepository,
    private val outbox: OutboxRepository,
    private val clock: TrustedClock,
) : WorkRepository {
    private val db
        get() = firebase.db

    private fun <T> forProfile(block: (Profile) -> Flow<T>): Flow<T> =
        auth.session
            .map { (it as? Session.Active)?.profile }
            .distinctUntilChanged()
            .flatMapLatest { p -> if (p == null) emptyFlow() else block(p) }

    private fun mine(collection: String, p: Profile): Query =
        db.collection(collection).whereEqualTo("userId", p.uid)

    private fun pending(p: Profile): Flow<List<OutboxItem>> =
        outbox.items.map { list -> list.filter { it.uid == p.uid } }

    override fun settings() = forProfile {
        db.collection("settings").document("current").snapshots().map { it.toSettings() }
    }

    override fun zone(): Flow<Zone?> = forProfile { p ->
        if (p.zoneId.isBlank()) flowOf(null)
        else db.collection("zones").document(p.zoneId).snapshots().map { it.toZone() }
    }

    override fun schedule(): Flow<ScheduleData> = forProfile { p ->
        val role: Flow<Map<Int, String>?> =
            if (p.idRoleJamKerja.isBlank()) flowOf(null)
            else
                db.collection("reference_absensi_role-jam-kerja")
                    .document(p.idRoleJamKerja)
                    .snapshots()
                    .map { it.roleDays() }
        combine(
            db.collection("shifts").snapshots(),
            role,
            db.collection("reference_absensi_jenis-roster").snapshots(),
            mine("roster", p).snapshots(),
            db.collection("reference_master_hari-libur").snapshots(),
        ) { shifts, roleDays, types, roster, holidays ->
            ScheduleData(
                shifts = shifts.documents.mapNotNull { it.toShift() }.associateBy { it.id },
                roleDays = roleDays,
                rosterTypes =
                    types.documents.associate {
                        it.id to
                            RosterType(
                                it.id,
                                it.str("nama", "name"),
                                it.int("status") == 0,
                                it.str("idJamKerja"),
                            )
                    },
                roster =
                    roster.documents
                        .flatMap { doc ->
                            (doc.get("hari") as? Map<*, *>).orEmpty().map { (day, type) ->
                                "${doc.str("bulan")}-$day" to type.toString()
                            }
                        }
                        .toMap(),
                holidays =
                    holidays.documents.associate { it.str("tanggal") to it.str("nama", "name") },
                defaultShiftId = p.shiftId,
            )
        }
    }

    override fun attendance(from: String, to: String): Flow<Map<String, Attendance>> =
        forProfile { p ->
            val rows =
                mine("attendance", p)
                    .whereGreaterThanOrEqualTo("recordDate", from)
                    .whereLessThanOrEqualTo("recordDate", to)
                    .orderBy("recordDate", Query.Direction.DESCENDING)
                    .snapshots()
            combine(rows, pending(p)) { snap, queue ->
                val map =
                    snap.documents
                        .associate { d -> d.str("recordDate") to d.toAttendance() }
                        .toMutableMap()
                // Urut mengirim: masuk selalu lebih dulu daripada pulang.
                queue
                    .filter { it.rejection == null }
                    .forEach { item ->
                        val punch = item.payload as? Payload.Punch ?: return@forEach
                        if (punch.recordDate in from..to)
                            map[punch.recordDate] = overlay(map[punch.recordDate], punch, p)
                    }
                map
            }
        }

    override fun activities(from: String, to: String): Flow<List<Activity>> = forProfile { p ->
        val rows =
            mine("activity_logs", p)
                .whereGreaterThanOrEqualTo("recordDate", from)
                .whereLessThanOrEqualTo("recordDate", to)
                .orderBy("recordDate", Query.Direction.DESCENDING)
                .snapshots()
        combine(rows, mine("verifikasi_aktivitas", p).snapshots(), pending(p)) {
            snap,
            reviews,
            queue ->
            val review = reviews.documents.associateBy { it.id }
            val sent =
                snap.documents
                    .filter {
                        it.str("activityAt").isNotBlank() && review[it.id]?.get("dihapus") != true
                    }
                    .map {
                        Activity(
                            it.id,
                            it.str("recordDate"),
                            it.str("activityAt"),
                            it.str("activityTime", "time"),
                            it.str("note", "description"),
                            it.str("photoUrl"),
                            it.str("address"),
                            review[it.id]?.str("status")?.ifBlank { null } ?: "PENDING",
                            it.dbl("latitude", "lat"),
                            it.dbl("longitude", "lng"),
                        )
                    }
            val waiting = queue.mapNotNull { item ->
                (item.payload as? Payload.Report)
                    ?.takeIf { it.recordDate in from..to && sent.none { s -> s.id == item.id } }
                    ?.let {
                        Activity(
                            item.id,
                            it.recordDate,
                            Clock.iso(it.atMillis),
                            Clock.hhmm(it.atMillis),
                            it.note,
                            "",
                            it.address,
                            if (item.rejection == null) "QUEUED" else "FAILED",
                        )
                    }
            }
            (waiting + sent).sortedByDescending { it.activityAt }
        }
    }

    override fun permissions(): Flow<List<Permission>> = forProfile { p ->
        val rows =
            mine("permissions", p).orderBy("createdAt", Query.Direction.DESCENDING).snapshots()
        combine(rows, pending(p)) { snap, queue ->
            val sent =
                snap.documents.map {
                    it.toPermission()
                }
            val waiting = queue.mapNotNull { item ->
                (item.payload as? Payload.Leave)
                    ?.takeIf { sent.none { s -> s.id == item.id } }
                    ?.let {
                        Permission(
                            item.id,
                            it.typeId,
                            it.typeName,
                            it.startDate,
                            it.endDate,
                            it.dayCount,
                            it.reason,
                            status = if (item.rejection == null) "QUEUED" else "FAILED",
                        )
                    }
            }
            waiting + sent
        }
    }

    override fun permissionTypes() = forProfile {
        db.collection("permission_types").snapshots().map { snap ->
            snap.documents
                .filter { it.get("isActive") == true }
                .map {
                    PermissionType(
                        it.id,
                        it.str("name"),
                        it.int("maxDays") ?: 1,
                        it.get("requiresAttachment") == true,
                        category = it.str("kategori"),
                    )
                }
                .sortedBy { it.name }
        }
    }

    override fun exemptions(): Flow<List<DayExemption>> = forProfile { p ->
        combine(
            mine("dispensasi_presensi", p).snapshots(),
            mine("kehadiran_kegiatan", p).snapshots(),
        ) { a, b ->
            a.documents
                .filter { it.str("status") in setOf("", "APPROVED", "DISETUJUI") }
                .map {
                    DayExemption(
                        it.str("tanggal"),
                        "KENDALA",
                        it.str("keterangan").ifBlank {
                            TeamBoard.DISPENSATIONS[it.int("dispensasi")].orEmpty()
                        },
                    )
                } +
                b.documents
                    .filter { it.str("status") in setOf("APPROVED", "DISETUJUI") }
                    .map { DayExemption(it.str("tanggal"), "KEGIATAN", it.str("namaKegiatan")) }
        }
    }

    override fun infos(): Flow<List<Info>> = forProfile { p ->
        db.collection("panduan").whereEqualTo("status", "TERBIT").snapshots().map { snap ->
            val today = Clock.dayKey(clock.nowMillis() ?: System.currentTimeMillis())
            snap.documents
                .filter { d ->
                    val from = d.str("mulaiTayang")
                    val to = d.str("selesaiTayang")
                    (from.isBlank() || from <= today) &&
                        (to.isBlank() || to >= today) &&
                        (d.str("tujuan") != "TERTENTU" ||
                            (d.get("instansi") as? List<*>).orEmpty().contains(p.kodeInstansi))
                }
                .map { d ->
                    val links =
                        (d.get("tautan") as? List<*>).orEmpty() +
                            (d.get("lampiran") as? List<*>).orEmpty()
                    Info(
                        d.id,
                        d.str("judul"),
                        if (d.str("jenis").contains("panduan", ignoreCase = true)) "PANDUAN"
                        else "PENGUMUMAN",
                        d.str("isi", "konten"),
                        d.str("prioritas").ifBlank { "NORMAL" },
                        d.get("sematkan") == true,
                        links
                            .mapNotNull { (it as? Map<*, *>)?.get("url") as? String }
                            .filter { it.startsWith("https://") },
                        (d.getTimestampOrNull("updatedAt") ?: d.getTimestampOrNull("createdAt"))
                            ?.toDate()
                            ?.time ?: 0,
                    )
                }
                .sortedWith(
                    compareByDescending<Info> { it.sematkan }
                        .thenByDescending {
                            mapOf("MENDESAK" to 2, "PENTING" to 1)[it.prioritas] ?: 0
                        }
                        .thenByDescending { it.updatedAtMillis }
                )
        }
    }

    override fun greeting(): Flow<String?> = forProfile {
        db.collection("ucapan")
            .snapshots()
            .map { snap ->
                snap.documents
                    .firstOrNull { it.notFalse("isActive") }
                    ?.str("teks", "name")
                    ?.ifBlank { null }
            }
            .onStart { emit(null) }
    }

    override suspend fun cancelPermission(id: String) {
        val ref = db.collection("permissions").document(id)
        val data =
            mapOf(
                "status" to "CANCELLED",
                "cancelledAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        runCatching {
                db.runTransaction {
                        it.update(ref, data)
                        null
                    }
                    .await()
            }
            .onFailure {
                throw UserError(
                    if (it.isDenied) "Pengajuan sudah diproses admin."
                    else "Gagal membatalkan. Periksa koneksi."
                )
            }
    }
}

internal fun DocumentSnapshot.getTimestampOrNull(key: String) =
    get(key) as? com.google.firebase.Timestamp

internal fun DocumentSnapshot.toPermission() =
    Permission(
        id,
        str("permissionTypeId"),
        str("permissionTypeName"),
        str("startDate"),
        str("endDate"),
        int("dayCount") ?: 0,
        str("reason"),
        str("attachmentUrl"),
        str("status"),
        str("reviewedBy"),
        getTimestampOrNull("createdAt")?.toDate()?.time ?: 0,
        str("userId"),
        str("userName"),
        str("employeeNumber"),
    )

private fun overlay(base: Attendance?, p: Payload.Punch, profile: Profile): Attendance {
    val a = base ?: Attendance("${profile.uid}_${p.recordDate}", p.recordDate)
    val time = Clock.hhmm(p.atMillis)
    return when {
        p.mode == PunchMode.IN && a.checkInTime.isBlank() ->
            a.copy(
                checkInTime = time,
                checkInAddress = p.address,
                checkInDistance = p.distance,
                checkInRadius = p.zone.radiusMeters,
                zoneName = p.zone.name,
                shiftName = p.shiftName,
                status = p.status,
            )
        p.mode == PunchMode.OUT && a.checkOutTime.isBlank() ->
            a.copy(
                checkOutTime = time,
                checkOutAddress = p.address,
                checkOutDistance = p.distance,
                status = p.status,
            )
        else -> a
    }
}

internal fun DocumentSnapshot.toAttendance() =
    Attendance(
        id,
        str("recordDate"),
        str("checkInTime"),
        str("checkOutTime"),
        str("checkInPhotoUrl"),
        str("checkOutPhotoUrl"),
        str("checkInAddress"),
        str("checkOutAddress"),
        dbl("checkInDistanceMeters"),
        dbl("checkOutDistanceMeters"),
        int("checkInZoneRadiusMeters"),
        str("zoneName"),
        str("shiftName"),
        str("status"),
        dbl("checkInLat"),
        dbl("checkInLng"),
        dbl("checkOutLat"),
        dbl("checkOutLng"),
        dbl("checkInAccuracyMeters"),
        dbl("checkOutAccuracyMeters"),
        str("userId"),
        get("deviceIntegrityFlagged") == true,
        str("deviceIntegrityCodes"),
    )

private fun DocumentSnapshot.toZone(): Zone? {
    val lat = dbl("latitude", "lat") ?: return null
    val lng = dbl("longitude", "lng") ?: return null
    return Zone(
        id,
        str("name"),
        str("address"),
        lat,
        lng,
        int("radiusMeters") ?: return null,
        get("isActive") == true,
    )
}

internal fun DocumentSnapshot.toShift(): Shift? {
    if (Clock.toMinutes(str("startTime")) == null || Clock.toMinutes(str("endTime")) == null)
        return null
    return Shift(
        id,
        str("name", "nama"),
        str("startTime"),
        str("endTime"),
        (get("daysOfWeek") as? List<*>)?.mapNotNull { it.asInt() } ?: listOf(1, 2, 3, 4, 5),
        int("lateThresholdMinutes") ?: 0,
        int("earlyLeaveThresholdMinutes") ?: 0,
        get("pulangHariBerikutnya") == true,
        int("checkInWindowStartMinutes"),
        int("checkInWindowEndMinutes"),
        int("checkOutWindowStartMinutes"),
        int("checkOutWindowEndMinutes"),
        Performance.parseEffective(str("weh")),
    )
}

internal fun DocumentSnapshot.roleDays(): Map<Int, String>? =
    (get("hari") as? Map<*, *>)
        ?.mapNotNull { (k, v) -> k.asInt()?.let { it to v?.toString().orEmpty() } }
        ?.toMap()

private fun DocumentSnapshot.toSettings(): AppSettings {
    val a = get("activityConfig") as? Map<*, *>
    return AppSettings(
        str("appVersion"),
        get("forceUpdate") == true,
        get("maintenanceMode") == true,
        str("maintenanceMessage"),
        ActivityConfig(
            a?.get("enabled") != false,
            a?.get("intervalMinutes").asInt()?.takeIf { it > 0 } ?: 120,
            a?.get("requirePhoto") != false,
            a?.get("requireLocation") != false,
            a?.get("requireLastActivityBeforeCheckout") != false,
        ),
    )
}
