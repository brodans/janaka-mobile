@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.janaka.presensi.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.janaka.presensi.domain.Allowance
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.CareerEntry
import com.janaka.presensi.domain.Duty
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.PerformanceRepository
import com.janaka.presensi.domain.PerformanceRules
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.Tariff
import com.janaka.presensi.domain.Tier
import com.janaka.presensi.domain.WorkTask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class PerformanceRepositoryImpl(
    private val firebase: Firebase,
    private val auth: AuthRepository,
    private val outbox: OutboxRepository,
) : PerformanceRepository {
    private val db
        get() = firebase.db

    private fun <T> forProfile(block: (Profile) -> Flow<T>): Flow<T> =
        auth.session
            .map { (it as? Session.Active)?.profile }
            .distinctUntilChanged()
            .flatMapLatest { p -> if (p == null) emptyFlow() else block(p) }

    private fun mine(collection: String, p: Profile): Query =
        db.collection(collection).whereEqualTo("userId", p.uid)

    /** Rentang disaring di HP, sehingga tidak perlu indeks gabungan baru di Firestore. */
    override fun tasks(from: String, to: String): Flow<List<WorkTask>> = forProfile { p ->
        combine(mine("tukin", p).snapshots(), outbox.items) { snap, queue ->
            val sent = snap.documents.map { it.toTask() }.filter { it.recordDate in from..to }
            val waiting =
                queue
                    .filter { it.uid == p.uid }
                    .mapNotNull { item ->
                        (item.payload as? Payload.Task)
                            ?.takeIf {
                                it.recordDate in from..to && sent.none { s -> s.id == item.id }
                            }
                            ?.let {
                                WorkTask(
                                    item.id,
                                    it.recordDate,
                                    it.kind,
                                    it.title,
                                    it.note,
                                    it.letterNumber,
                                    it.start,
                                    it.end,
                                    status = if (item.rejection == null) "QUEUED" else "FAILED",
                                )
                            }
                    }
            (waiting + sent).sortedByDescending { it.start }
        }
    }

    private class Settings(
        val tariff: Tariff,
        val scores: Map<String, Double>,
        val categories: Map<String, String>,
    )

    private class Pay(val allowance: Allowance?, val tax: Double?)

    override fun rules(year: Int): Flow<PerformanceRules> = forProfile { p ->
        val settings =
            combine(
                db.collection("setting_aplikasi").snapshots(),
                db.collection("master_cuti_tpp").snapshots(),
                db.collection("permission_types").snapshots(),
            ) { apps, leaves, types ->
                Settings(
                    currentTariff(apps.documents, "$year-12-31"),
                    leaves.documents
                        .mapNotNull { d ->
                            d.dbl("skor")?.let { d.str("nama", "name").trim().lowercase() to it }
                        }
                        .toMap(),
                    types.documents.associate { it.id to it.str("kategori") },
                )
            }
        val scores =
            combine(
                db.collection("skor_skp")
                    .document(p.uid)
                    .snapshots()
                    .map { d -> (d.get("skor") as? Map<*, *>)?.get("$year").asDouble() }
                    .onStart { emit(null) },
                mine("skor_hukuman", p).snapshots().map { snap ->
                    val doc =
                        snap.documents.firstOrNull {
                            it.str("tahun") == "$year" || it.id == "${p.uid}_$year"
                        }
                    (doc?.get("skor") as? Map<*, *>)
                        .orEmpty()
                        .mapNotNull { (k, v) ->
                            v.asDouble()?.let { k.toString().padStart(2, '0') to it }
                        }
                        .toMap()
                },
            ) { skp, penalties ->
                skp to penalties
            }
        combine(settings, scores, pay(p, year)) { s, (skp, penalties), pay ->
            PerformanceRules(
                s.tariff,
                s.scores,
                s.categories,
                skp,
                penalties,
                pay.allowance,
                pay.tax,
            )
        }
    }

    private fun pay(p: Profile, year: Int): Flow<Pay> {
        val type =
            if (p.kodeInstansi.isBlank()) flowOf("")
            else
                db.collection("master_instansi")
                    .whereEqualTo("kode", p.kodeInstansi)
                    .snapshots()
                    .map { it.documents.firstOrNull()?.str("idTipe").orEmpty() }
        return combine(
            type,
            db.collection("master_tpp").snapshots(),
            db.collection("master_pajak_tpp").snapshots(),
            db.collection("reference_master_pajaktpp").snapshots(),
        ) { agencyType, amounts, taxes, taxTypes ->
            val amount =
                amounts.documents.firstOrNull {
                    p.idJabatan.isNotBlank() &&
                        it.str("idJabatan") == p.idJabatan &&
                        it.str("idKelasJabatan") == p.idKelasJabatan &&
                        it.str("idTipe") == agencyType
                }
            val tax =
                taxes.documents
                    .filter {
                        it.str("kodeGolonganAkhir") == p.kodeGolongan &&
                            (it.int("tahunAwal") ?: 0) <= year &&
                            (it.int("tahunAkhir")?.takeIf { y -> y > 0 } ?: 9999) >= year
                    }
                    .maxByOrNull { it.str("tanggal") }
            Pay(
                amount?.let {
                    Allowance(
                        (it.dbl("tukin") ?: 0.0).toLong(),
                        (it.dbl("kehadiran") ?: 0.0).toLong(),
                    )
                },
                tax?.let { t ->
                    t.taxPercent()
                        ?: taxTypes.documents
                            .firstOrNull { it.id == t.str("idPajak") }
                            ?.taxPercent()
                },
            )
        }
    }

    override fun duties(): Flow<List<Duty>> = forProfile { p ->
        combine(
            db.collection("reference_system_setting-tupoksi").snapshots(),
            db.collection("reference_master_tupoksi").snapshots(),
        ) { own, shared ->
            val list =
                own.documents
                    .filter {
                        it.str("kodeInstansi") == p.kodeInstansi &&
                            (it.str("kodeUnor").isBlank() || it.str("kodeUnor") == p.kodeUnor)
                    }
                    .ifEmpty { shared.documents }
            list
                .mapNotNull { d ->
                    d.str("tupoksi", "nama", "indikatorKerja", "name")
                        .ifBlank { null }
                        ?.let { Duty(d.id, it) }
                }
                .distinctBy { it.name }
                .sortedBy { it.name }
        }
    }

    override fun careers(): Flow<List<CareerEntry>> = forProfile { p ->
        fun history(name: String) = db.collection(name).whereEqualTo("idPegawai", p.uid).snapshots()
        combine(
            history("pegawai_unit_kerja_histori"),
            history("pegawai_plt_histori"),
            history("pegawai_role_jam_kerja_histori"),
            db.collection("master_unor").snapshots(),
            db.collection("reference_absensi_role-jam-kerja").snapshots(),
        ) { units, acting, roles, unitNames, roleNames ->
            val unit =
                unitNames.documents.associate { it.str("kode", "code") to it.str("nama", "name") }
            val role = roleNames.documents.associate { it.id to it.str("nama", "name") }
            fun DocumentSnapshot.entry(kind: String, title: String, detail: String) =
                CareerEntry(
                    id,
                    kind,
                    title.ifBlank { "Tidak bernama" },
                    detail,
                    str("tglMulai", "tmt").take(10),
                    str("tglSelesai").take(10),
                    str("noSk", "noSurat"),
                )
            (units.documents.map {
                    it.entry("UNIT", unit[it.str("kodeUnor")].orEmpty(), it.str("keterangan"))
                } +
                    acting.documents.map {
                        it.entry(
                            "PLT",
                            unit[it.str("kodeUnor")].orEmpty(),
                            it.str("keterangan").ifBlank { "Pelaksana tugas" },
                        )
                    } +
                    roles.documents.map {
                        it.entry(
                            "JAM",
                            role[it.str("idRoleJamKerja")].orEmpty(),
                            it.str("keterangan"),
                        )
                    })
                .sortedByDescending { it.start }
        }
    }

    override fun lockedMonths(): Flow<Set<String>> = forProfile { p ->
        if (p.kodeInstansi.isBlank()) flowOf(emptySet())
        else
            db.collection("posting_kunci")
                .whereEqualTo("kodeInstansi", p.kodeInstansi)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .filter { it.get("locked") == true }
                        .map { it.str("period") }
                        .toSet()
                }
    }
}

internal fun Any?.asDouble(): Double? =
    when (this) {
        is Number -> toDouble()
        is String -> trim().replace(',', '.').toDoubleOrNull()
        else -> null
    }

internal fun DocumentSnapshot.toTask() =
    WorkTask(
        id = id,
        recordDate = str("tanggal").take(10),
        kind = str("jenis").ifBlank { "Tupoksi" },
        title = str("tugas"),
        note = str("keterangan"),
        letterNumber = str("noSurat"),
        start = str("tglMulai").ifBlank { str("tanggal") },
        end = str("tglSelesai"),
        attachmentUrl = str("lampiran"),
        status = str("status").ifBlank { "PENDING" },
        reviewedBy = str("reviewedBy"),
        userId = str("userId"),
        userName = str("userName"),
        employeeNumber = str("employeeNumber"),
    )

/** Tarif dibaca dari `persen`, atau dari namanya, misalnya "PPh 21 - 5%". */
private fun DocumentSnapshot.taxPercent(): Double? =
    get("persen").asDouble()
        ?: Regex("(\\d+(?:[.,]\\d+)?)\\s*%")
            .find(str("nama", "name"))
            ?.groupValues
            ?.get(1)
            .asDouble()

/** TMT terbaru yang tidak melewati [day]; bila tidak ada, yang paling lama. */
private fun currentTariff(rows: List<DocumentSnapshot>, day: String): Tariff {
    val sorted = rows.sortedByDescending { it.str("tmtBerlaku") }
    val t =
        (sorted.firstOrNull { it.str("tmtBerlaku").isBlank() || it.str("tmtBerlaku") <= day }
                ?: sorted.lastOrNull())
            ?.get("tarif") as? Map<*, *> ?: return Tariff()
    fun number(v: Any?) = v.asDouble()?.takeIf { it > 0 } ?: 0.0
    fun tiers(v: Any?) =
        (v as? List<*>)
            .orEmpty()
            .mapNotNull { it as? Map<*, *> }
            .map { Tier(it["sampai"].asInt()?.takeIf { n -> n > 0 }, number(it["persen"])) }
            .sortedBy { it.upTo ?: Int.MAX_VALUE }
    return Tariff(
        tiers(t["telat"]),
        tiers(t["pulangCepat"]),
        number(t["tanpaPulang"]),
        number(t["alpa"]),
        (t["izin"] as? Map<*, *>).orEmpty().entries.associate { (k, v) ->
            k.toString() to number(v)
        },
        if (t["iwp"] == null) 1.0 else number(t["iwp"]),
        if (t["bpjs"] == null) 4.0 else number(t["bpjs"]),
    )
}
