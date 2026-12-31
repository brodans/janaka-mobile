@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.janaka.presensi.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayExemption
import com.janaka.presensi.domain.Member
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.PhotoRequest
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.ReviewStatus
import com.janaka.presensi.domain.RosterType
import com.janaka.presensi.domain.ScheduleData
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TeamDay
import com.janaka.presensi.domain.TeamRepository
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.WorkTask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class TeamRepositoryImpl(private val firebase: Firebase, private val auth: AuthRepository) :
    TeamRepository {
    private val db
        get() = firebase.db

    private fun <T> forStaff(block: (Profile) -> Flow<T>): Flow<T> =
        auth.session
            .map { (it as? Session.Active)?.profile }
            .distinctUntilChanged()
            .flatMapLatest { p -> if (p == null || !p.isStaff) emptyFlow() else block(p) }

    private fun me(): Profile =
        (auth.session.value as? Session.Active)?.profile
            ?: throw UserError("Sesi berakhir. Masuk lagi.")

    override fun members(): Flow<List<Member>> = forStaff { me ->
        val users: Query =
            db.collection("users").let {
                if (me.seesAllAgencies) it else it.whereEqualTo("kodeInstansi", me.kodeInstansi)
            }
        combine(
            users.snapshots(),
            db.collection("master_instansi").snapshots(),
            db.collection("master_unor").snapshots(),
        ) { snap, agencies, units ->
            val agency =
                agencies.documents.associate { it.str("kode", "code") to it.str("nama", "name") }
            val unit =
                units.documents.associate { it.str("kode", "code") to it.str("nama", "name") }
            snap.documents
                .map { d ->
                    val p = d.toProfile()
                    Member(
                        p,
                        agency[p.kodeInstansi].orEmpty().ifBlank { p.instansiName },
                        unit[p.kodeUnor].orEmpty().ifBlank { p.unitKerja },
                    )
                }
                .filter {
                    it.profile.employeeNumber.isNotBlank() ||
                        it.profile.role in setOf("PEGAWAI", "USER")
                }
                .sortedBy { it.name.lowercase() }
        }
    }

    private class Plans(
        val base: ScheduleData,
        val roles: Map<String, Map<Int, String>?>,
        val roster: Map<String, Map<String, String>>,
    )

    private class Records(
        val attendance: Map<String, Attendance>,
        val leave: Map<String, List<Permission>>,
        val exempt: Map<String, DayExemption>,
    )

    private fun plans(day: String): Flow<Plans> =
        combine(
            db.collection("shifts").snapshots(),
            db.collection("reference_absensi_role-jam-kerja").snapshots(),
            db.collection("reference_absensi_jenis-roster").snapshots(),
            db.collection("reference_master_hari-libur").snapshots(),
            db.collection("roster").whereEqualTo("bulan", day.take(7)).snapshots(),
        ) { shifts, roles, types, holidays, roster ->
            Plans(
                ScheduleData(
                    shifts = shifts.documents.mapNotNull { it.toShift() }.associateBy { it.id },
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
                    holidays =
                        holidays.documents.associate {
                            it.str("tanggal") to it.str("nama", "name")
                        },
                ),
                roles.documents.associate { it.id to it.roleDays() },
                roster.documents.associate { d ->
                    d.str("userId") to
                        (d.get("hari") as? Map<*, *>)
                            .orEmpty()
                            .map { (k, v) -> "${d.str("bulan")}-$k" to v.toString() }
                            .toMap()
                },
            )
        }

    private fun records(day: String): Flow<Records> =
        combine(
            db.collection("attendance").whereEqualTo("recordDate", day).snapshots(),
            // Izin terpanjang satu tahun; yang mulai lebih awal dari itu tidak mungkin masih
            // berlaku.
            db.collection("permissions")
                .whereGreaterThanOrEqualTo("startDate", Clock.plusDays(day, -366))
                .whereLessThanOrEqualTo("startDate", day)
                .snapshots(),
            db.collection("dispensasi_presensi").whereEqualTo("tanggal", day).snapshots(),
            db.collection("kehadiran_kegiatan").whereEqualTo("tanggal", day).snapshots(),
        ) { attendance, leave, problems, events ->
            fun QuerySnapshot.exempt(kind: String, blankOk: Boolean) =
                documents
                    .filter {
                        it.str("status").let { s ->
                            s == "APPROVED" || s == "DISETUJUI" || (blankOk && s.isBlank())
                        }
                    }
                    .associate {
                        it.str("userId") to
                            DayExemption(day, kind, it.str("namaKegiatan", "keterangan"))
                    }
            Records(
                attendance.documents.map { it.toAttendance() }.associateBy { it.userId },
                leave.documents
                    .map { it.toPermission() }
                    .filter { it.endDate >= day }
                    .groupBy { it.userId },
                events.exempt("KEGIATAN", false) + problems.exempt("KENDALA", true),
            )
        }

    override fun day(day: String): Flow<TeamDay> =
        combine(members(), plans(day), records(day)) { members, plans, records ->
            val active = members.filter { it.profile.isActive }
            TeamDay(
                day,
                active,
                records.attendance,
                records.leave,
                records.exempt,
                active.associate { m ->
                    m.id to
                        plans.base.copy(
                            roleDays = plans.roles[m.profile.idRoleJamKerja],
                            roster = plans.roster[m.id].orEmpty(),
                            defaultShiftId = m.profile.shiftId,
                        )
                },
            )
        }

    /** Admin OPD hanya melihat pengajuan pegawai di instansinya. */
    private fun <T> scoped(rows: Flow<List<T>>, userId: (T) -> String): Flow<List<T>> =
        combine(rows, members()) { list, members ->
            val ids = members.map { it.id }.toSet()
            list.filter { userId(it) in ids }
        }

    override fun leaveRequests(): Flow<List<Permission>> = forStaff {
        scoped(
            db.collection("permissions")
                .whereGreaterThanOrEqualTo(
                    "startDate",
                    Clock.plusDays(Clock.dayKey(System.currentTimeMillis()), -90),
                )
                .snapshots()
                .map { snap ->
                    snap.documents
                        .map { it.toPermission() }
                        .sortedByDescending { it.createdAtMillis }
                }
        ) {
            it.userId
        }
    }

    private fun range(collection: String, field: String, from: String, to: String) =
        db.collection(collection)
            .whereGreaterThanOrEqualTo(field, from)
            .whereLessThanOrEqualTo(field, to)
            .snapshots()

    override fun activityReviews(from: String, to: String): Flow<List<Activity>> = forStaff {
        scoped(
            combine(
                range("activity_logs", "recordDate", from, to),
                range("verifikasi_aktivitas", "recordDate", from, to),
            ) { logs, reviews ->
                val review = reviews.documents.associateBy { it.id }
                logs.documents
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
                            it.str("userId"),
                            it.str("userName"),
                            it.str("employeeNumber"),
                        )
                    }
                    .sortedByDescending { it.activityAt }
            }
        ) {
            it.userId
        }
    }

    override fun taskReviews(from: String, to: String): Flow<List<WorkTask>> = forStaff {
        scoped(
            range("tukin", "tanggal", from, to).map { snap ->
                snap.documents.map { it.toTask() }.sortedByDescending { it.start }
            }
        ) {
            it.userId
        }
    }

    override fun photoRequests(): Flow<List<PhotoRequest>> = forStaff {
        combine(
            db.collection("pegawai_foto").whereEqualTo("status", "PENDING").snapshots(),
            members(),
        ) { snap, members ->
            val byId = members.associateBy { it.id }
            snap.documents.mapNotNull { d ->
                byId[d.id]?.let {
                    PhotoRequest(
                        d.id,
                        it.name,
                        it.profile.employeeNumber,
                        d.str("url"),
                        it.profile.photoUrl,
                    )
                }
            }
        }
    }

    private fun review(status: ReviewStatus) =
        mapOf(
            "status" to status.code,
            "reviewedBy" to me().displayName,
            "reviewedAt" to Clock.iso(System.currentTimeMillis()),
            "updatedAt" to FieldValue.serverTimestamp(),
        )

    /** Perubahan dan jejak auditnya masuk bersama, atau tidak sama sekali. */
    private suspend fun write(
        collection: String,
        id: String,
        data: Map<String, Any?>,
        action: String,
        detail: String,
        route: String,
        more: List<Triple<String, String, Map<String, Any?>>> = emptyList(),
    ) {
        val me = me()
        try {
            withTimeout(20_000) {
                firebase.db
                    .runTransaction { tx ->
                        tx.set(db.collection(collection).document(id), data, SetOptions.merge())
                        more.forEach { (c, i, d) ->
                            tx.set(db.collection(c).document(i), d, SetOptions.merge())
                        }
                        tx.set(
                            db.collection("audit_logs").document(),
                            mapOf(
                                "actorUid" to me.uid,
                                "action" to action,
                                "entity" to collection,
                                "entityId" to id,
                                "route" to route,
                                "detail" to "$detail (mobile)",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                        null
                    }
                    .await()
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw UserError("Server tidak merespons. Coba lagi.")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            throw UserError(
                if (e.isDenied)
                    "Ditolak server. Anda tidak berwenang atau periodenya sudah dikunci."
                else "Gagal menyimpan. Periksa koneksi."
            )
        }
    }

    override suspend fun reviewLeave(item: Permission, status: ReviewStatus) =
        write(
            "permissions",
            item.id,
            review(status),
            "APPROVE",
            status.code,
            "/absensi/ijin-cuti-pegawai",
        )

    override suspend fun reviewActivity(item: Activity, status: ReviewStatus) =
        write(
            "verifikasi_aktivitas",
            item.id,
            review(status) + mapOf("recordDate" to item.recordDate, "userId" to item.userId),
            "APPROVE",
            status.code,
            "/absensi/daftar-tukin-pegawai",
        )

    override suspend fun reviewTask(item: WorkTask, status: ReviewStatus) =
        write(
            "tukin",
            item.id,
            review(status),
            "APPROVE",
            status.code,
            "/absensi/daftar-tukin-pegawai",
        )

    override suspend fun reviewPhoto(item: PhotoRequest, approve: Boolean) {
        val now = FieldValue.serverTimestamp()
        val decision =
            mapOf(
                "status" to if (approve) "APPROVED" else "REJECTED",
                "reviewedAt" to Clock.iso(System.currentTimeMillis()),
                "reviewedBy" to me().uid,
                "updatedAt" to now,
            ) + if (approve) mapOf("fotoSebelum" to item.currentUrl) else emptyMap()
        val user =
            if (approve)
                listOf(
                    Triple(
                        "users",
                        item.userId,
                        mapOf<String, Any?>("photoUrl" to item.url, "updatedAt" to now),
                    )
                )
            else emptyList()
        write(
            "pegawai_foto",
            item.userId,
            decision,
            "APPROVE",
            if (approve) "Foto disetujui" else "Foto ditolak",
            "/master/pegawai",
            user,
        )
    }

    override suspend fun resetDevice(member: Member) =
        write(
            "users",
            member.id,
            mapOf(
                "boundDeviceId" to FieldValue.delete(),
                "boundDeviceLabel" to FieldValue.delete(),
                "boundAt" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            "UPDATE",
            "Reset IMEI",
            "/master/pegawai",
        )

    override suspend fun setActive(member: Member, active: Boolean) {
        if (member.id == me().uid) throw UserError("Anda tidak dapat menonaktifkan akun sendiri.")
        write(
            "users",
            member.id,
            mapOf("isActive" to active, "updatedAt" to FieldValue.serverTimestamp()),
            "UPDATE",
            if (active) "Aktifkan" else "Nonaktifkan",
            "/master/pegawai",
        )
    }

    override suspend fun addDispensation(member: Member, day: String, kind: Int, note: String) {
        val now = FieldValue.serverTimestamp()
        write(
            "dispensasi_presensi",
            "${member.id}_${day}_$kind",
            mapOf(
                "userId" to member.id,
                "userName" to member.name,
                "employeeNumber" to member.profile.employeeNumber,
                "tanggal" to day,
                "jam" to "",
                "dispensasi" to kind,
                "keterangan" to note.trim(),
                "lampiran" to "",
                "status" to "APPROVED",
                "createdAt" to now,
                "updatedAt" to now,
            ),
            "CREATE",
            "Kendala teknis",
            "/absensi/dispensasi-presensi",
        )
    }
}
