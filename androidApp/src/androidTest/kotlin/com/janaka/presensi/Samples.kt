package com.janaka.presensi

import android.os.SystemClock
import com.janaka.presensi.domain.*
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module

/** Rabu pagi yang tetap, supaya gambar layar sama pada setiap jalan. */
private object SampleClock : TrustedClock {
    private val base = OffsetDateTime.parse("2026-12-16T10:05:00+07:00").toInstant().toEpochMilli()
    private val started = SystemClock.elapsedRealtime()

    override fun nowMillis() = base + SystemClock.elapsedRealtime() - started

    override fun elapsedMillis() = SystemClock.elapsedRealtime()

    override suspend fun sync() = true
}

private const val TODAY = "2026-12-16"
private const val PHOTO = "https://res.cloudinary.com/demo/image/upload/sample.jpg"
private val SHIFT = Shift("pagi", "Jam kerja pagi", "07:30", "16:00", listOf(1, 2, 3, 4, 5), 5, 5)
private val SCHEDULE =
    ScheduleData(
        shifts = mapOf("pagi" to SHIFT),
        holidays = mapOf("2026-12-25" to "Hari Raya Natal", "2027-01-01" to "Tahun Baru"),
        defaultShiftId = "pagi",
    )
private val ZONE = Zone("z1", "Kantor Contoh", "Jalan Merdeka 1", -7.4246, 109.2396, 100)

private fun person(n: Int, name: String, role: String = "PEGAWAI") =
    Profile(
        uid = "u$n",
        displayName = name,
        employeeNumber = "19900101201501100$n",
        role = role,
        jabatan = "Analis Kepegawaian Ahli Pertama",
        unitKerja = "Bidang Umum",
        instansiName = "Dinas Contoh",
        kodeInstansi = "D1",
        golonganName = "III/b",
        statusPegawaiName = "PNS",
        phone = "080000000000",
        zoneId = "z1",
        shiftId = "pagi",
        boundDeviceId = if (n == 4) "" else "AND-contoh-$n",
        boundDeviceLabel = if (n == 4) "" else "HP contoh",
    )

private val ME = person(1, "Pegawai Contoh Satu", "ADMIN_OPD")
private val PEOPLE =
    listOf(
        ME,
        person(2, "Pegawai Contoh Dua"),
        person(3, "Pegawai Contoh Tiga"),
        person(4, "Pegawai Contoh Empat"),
    )

private object SampleAuth : AuthRepository {
    override val session = MutableStateFlow<Session>(Session.SignedOut())

    override suspend fun login(username: String, password: String) {
        session.value = Session.Active(ME)
    }

    override suspend fun logout() {
        session.value = Session.SignedOut()
    }

    override suspend fun changePassword(current: String, new: String) = Unit

    override suspend fun updateContactEmail(email: String) = Unit

    override suspend fun submitProfilePhoto(jpeg: ByteArray) = Unit

    override fun pendingPhotoStatus() = flowOf<String?>(null)
}

private fun record(day: String, n: Int, uid: String = "u1"): Attendance {
    val late = n % 6 == 0
    return Attendance(
        id = "${uid}_$day",
        recordDate = day,
        checkInTime = if (late) "07:52" else "07:${10 + n % 15}",
        checkOutTime = if (day == TODAY) "" else "16:0${n % 9}",
        checkInPhotoUrl = PHOTO,
        checkOutPhotoUrl = if (day == TODAY) "" else PHOTO,
        checkInAddress = "Jalan Merdeka 1",
        checkInDistance = 21.0,
        checkInRadius = 100,
        zoneName = ZONE.name,
        shiftName = SHIFT.name,
        status = if (late) "LATE" else "CHECKED_IN",
        checkInLat = ZONE.latitude + 0.0001,
        checkInLng = ZONE.longitude + 0.0001,
        checkInAccuracy = 8.0,
        userId = uid,
        flagged = uid == "u3",
        flags = if (uid == "u3") "DEVELOPER_OPTIONS" else "",
    )
}

private val DAYS =
    generateSequence("2026-01-02") { Clock.plusDays(it, 1) }
        .takeWhile { it <= TODAY }
        .filter { Clock.isoWeekday(it) <= 5 && !it.startsWith("2026-12-0") }
        .toList()

private fun leave(id: String, uid: String, status: String, start: String, end: String) =
    Permission(
        id,
        "t1",
        "Cuti tahunan",
        start,
        end,
        2,
        "Keperluan keluarga di luar kota",
        "",
        status,
        "",
        1,
        uid,
        "Pegawai Contoh",
        "199001012015011002",
    )

private object SampleWork : WorkRepository {
    override fun settings() = flowOf(AppSettings())

    override fun zone(): Flow<Zone?> = flowOf(ZONE)

    override fun schedule() = flowOf(SCHEDULE)

    override fun attendance(from: String, to: String) =
        flowOf(
            DAYS.withIndex()
                .filter { it.value in from..to }
                .associate { it.value to record(it.value, it.index) }
        )

    override fun activities(from: String, to: String) =
        flowOf(if (TODAY in from..to) listOf(ACTIVITY) else emptyList())

    override fun permissions() =
        flowOf(
            listOf(
                leave("p1", "u1", "APPROVED", "2026-12-03", "2026-12-04"),
                leave("p2", "u1", "PENDING", "2026-12-28", "2026-12-29"),
            )
        )

    override fun permissionTypes() =
        flowOf(
            listOf(
                PermissionType("t1", "Cuti tahunan", 12),
                PermissionType("t2", "Izin sakit", 3, true),
            )
        )

    override fun exemptions() =
        flowOf(listOf(DayExemption("2026-12-08", "KENDALA", "Server gangguan")))

    override fun infos() =
        flowOf(
            listOf(
                Info(
                    "i1",
                    "Apel pagi hari Senin",
                    "PENGUMUMAN",
                    "<p>Apel dimulai <b>07.15</b>.</p><ul><li>Bawa kartu pegawai</li></ul>",
                    "MENDESAK",
                    true,
                ),
                Info(
                    "i2",
                    "Cara mengajukan cuti",
                    "PANDUAN",
                    "<p>Buka menu <b>Izin</b>, lalu ketuk ajukan.</p>",
                ),
            )
        )

    override fun greeting() = flowOf<String?>("Selamat bekerja.")

    override suspend fun cancelPermission(id: String) = Unit
}

private val ACTIVITY =
    Activity(
        "a1",
        TODAY,
        "2026-12-16T02:00:00Z",
        "09:00",
        "Menyusun laporan bulanan",
        "",
        "Jalan Merdeka 1",
        "PENDING",
        ZONE.latitude,
        ZONE.longitude,
        "u2",
        "Pegawai Contoh Dua",
        "199001012015011002",
    )

private fun task(id: String, day: String, status: String) =
    WorkTask(
        id,
        day,
        "Tupoksi",
        "Memeriksa berkas kenaikan pangkat",
        "12 berkas selesai",
        "",
        "${day}T08:00",
        "${day}T12:30",
        "",
        status,
        "",
        false,
        "u2",
        "Pegawai Contoh Dua",
        "199001012015011002",
    )

private object SamplePerformance : PerformanceRepository {
    override fun tasks(from: String, to: String) =
        flowOf(
            listOf(task("k1", TODAY, "PENDING"), task("k2", "2026-12-15", "APPROVED")).filter {
                it.recordDate in from..to
            }
        )

    override fun rules(year: Int) =
        flowOf(
            PerformanceRules(
                Tariff(
                    listOf(Tier(30, 0.5), Tier(null, 1.5)),
                    listOf(Tier(30, 0.5), Tier(null, 1.5)),
                    1.5,
                    3.0,
                ),
                skp = 90.0,
                allowance = Allowance(2_500_000, 1_500_000),
                taxPercent = 5.0,
            )
        )

    override fun duties() =
        flowOf(listOf(Duty("d1", "Memeriksa berkas"), Duty("d2", "Menyusun laporan")))

    override fun careers() =
        flowOf(
            listOf(
                CareerEntry("c1", "UNIT", "Bidang Umum", "Mutasi", "2024-01-01", "", "800/1"),
                CareerEntry(
                    "c2",
                    "PLT",
                    "Sekretariat",
                    "Pelaksana tugas",
                    "2023-01-01",
                    "2023-06-30",
                    "",
                ),
            )
        )

    override fun lockedMonths() = flowOf(setOf("2026-11"))
}

private object SampleTeam : TeamRepository {
    private val list = PEOPLE.map {
        Member(it, "Dinas Contoh", if (it.uid == "u4") "Sekretariat" else "Bidang Umum")
    }

    override fun members() = flowOf(list)

    override fun day(day: String) =
        flowOf(
            TeamDay(
                day,
                list,
                listOf("u1", "u2", "u3").withIndex().associate { (i, u) ->
                    u to record(day, i + 5, u)
                },
                emptyMap(),
                emptyMap(),
                list.associate { it.id to SCHEDULE },
            )
        )

    override fun leaveRequests() =
        flowOf(listOf(leave("p9", "u2", "PENDING", "2026-12-21", "2026-12-22")))

    override fun activityReviews(from: String, to: String) = flowOf(listOf(ACTIVITY))

    override fun taskReviews(from: String, to: String) =
        flowOf(listOf(task("k9", TODAY, "PENDING")))

    override fun photoRequests() =
        flowOf(listOf(PhotoRequest("u2", "Pegawai Contoh Dua", "199001012015011002", PHOTO, "")))

    override suspend fun reviewLeave(item: Permission, status: ReviewStatus) = Unit

    override suspend fun reviewActivity(item: Activity, status: ReviewStatus) = Unit

    override suspend fun reviewTask(item: WorkTask, status: ReviewStatus) = Unit

    override suspend fun reviewPhoto(item: PhotoRequest, approve: Boolean) = Unit

    override suspend fun resetDevice(member: Member) = Unit

    override suspend fun setActive(member: Member, active: Boolean) = Unit

    override suspend fun addDispensation(member: Member, day: String, kind: Int, note: String) =
        Unit
}

private object SampleOutbox : OutboxRepository {
    override val items = MutableStateFlow<List<OutboxItem>>(emptyList())

    override suspend fun submit(profile: Profile, payload: Payload, photo: ByteArray?) =
        SendResult.SENT

    override suspend fun flush() = Unit

    override suspend fun retry(id: String) = Unit

    override suspend fun discard(id: String) = Unit
}

private object SampleUpdates : UpdateRepository {
    override val state = MutableStateFlow<UpdateState>(UpdateState.UpToDate)

    override suspend fun check() = Unit

    override suspend fun download() = Unit

    override fun canInstall() = true

    override fun openInstallPermission() = Unit

    override fun install() = Unit
}

val sampleModule = module {
    single<TrustedClock> { SampleClock }
    single<AuthRepository> { SampleAuth }
    single<WorkRepository> { SampleWork }
    single<PerformanceRepository> { SamplePerformance }
    single<TeamRepository> { SampleTeam }
    single<OutboxRepository> { SampleOutbox }
    single<UpdateRepository> { SampleUpdates }
}
