package com.janaka.presensi.domain

import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val uid: String,
    val displayName: String = "",
    val employeeNumber: String = "",
    val email: String = "",
    val role: String = "",
    val jabatan: String = "",
    val unitKerja: String = "",
    val instansiName: String = "",
    val kodeInstansi: String = "",
    val golonganName: String = "",
    val statusPegawaiName: String = "",
    val phone: String = "",
    val emailKontak: String = "",
    val photoUrl: String = "",
    val zoneId: String = "",
    val shiftId: String = "",
    val idRoleJamKerja: String = "",
    val isActive: Boolean = true,
    val boundDeviceId: String = "",
    val boundDeviceLabel: String = "",
) {
    val isStaff: Boolean get() = role in setOf("SUPER_ADMIN", "ADMIN", "ADMIN_OPD", "ADMIN_KEUANGAN")
}

@Serializable
data class Zone(
    val id: String,
    val name: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val isActive: Boolean = true,
)

@Serializable
data class Shift(
    val id: String,
    val name: String,
    val startTime: String,
    val endTime: String,
    /** 1 = Senin sampai 7 = Minggu. */
    val daysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5),
    val lateThresholdMinutes: Int = 0,
    val earlyLeaveThresholdMinutes: Int = 0,
    val pulangHariBerikutnya: Boolean = false,
    /** Jendela scan dalam menit di sekitar jam masuk/pulang; null berarti tidak dibatasi. */
    val checkInOpensBefore: Int? = null,
    val checkInClosesAfter: Int? = null,
    val checkOutOpensBefore: Int? = null,
    val checkOutClosesAfter: Int? = null,
)

@Serializable
data class RosterType(val id: String, val nama: String = "", val libur: Boolean = false, val idJamKerja: String = "")

/** Semua yang dibutuhkan untuk menentukan jadwal pegawai pada suatu tanggal. */
@Serializable
data class ScheduleData(
    val shifts: Map<String, Shift> = emptyMap(),
    /** Hari (1–7) ke id shift; null bila pegawai tidak memakai role jam kerja. */
    val roleDays: Map<Int, String>? = null,
    val rosterTypes: Map<String, RosterType> = emptyMap(),
    /** `yyyy-MM-dd` ke id jenis roster. */
    val roster: Map<String, String> = emptyMap(),
    /** `yyyy-MM-dd` ke nama libur. */
    val holidays: Map<String, String> = emptyMap(),
    val defaultShiftId: String = "",
)

@Serializable
data class Attendance(
    val id: String,
    val recordDate: String,
    val checkInTime: String = "",
    val checkOutTime: String = "",
    val checkInPhotoUrl: String = "",
    val checkOutPhotoUrl: String = "",
    val checkInAddress: String = "",
    val checkOutAddress: String = "",
    val checkInDistance: Double? = null,
    val checkOutDistance: Double? = null,
    val checkInRadius: Int? = null,
    val zoneName: String = "",
    val shiftName: String = "",
    val status: String = "",
)

@Serializable
data class PermissionType(
    val id: String,
    val name: String,
    val maxDays: Int = 1,
    val requiresAttachment: Boolean = false,
    val isActive: Boolean = true,
)

@Serializable
data class Permission(
    val id: String,
    val typeId: String = "",
    val typeName: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val dayCount: Int = 0,
    val reason: String = "",
    val attachmentUrl: String = "",
    val status: String = "PENDING",
    val reviewedBy: String = "",
)

@Serializable
data class Activity(
    val id: String,
    val recordDate: String,
    val activityAt: String = "",
    val time: String = "",
    val note: String = "",
    val photoUrl: String = "",
    val address: String = "",
    /** PENDING, APPROVED, atau REJECTED dari verifikasi Admin. */
    val status: String = "PENDING",
)

@Serializable
data class Info(
    val id: String,
    val judul: String,
    val jenis: String,
    val isi: String,
    val prioritas: String = "NORMAL",
    val sematkan: Boolean = false,
    val tautan: List<String> = emptyList(),
    val updatedAtMillis: Long = 0,
)

/** Hari yang dibebaskan Admin: dispensasi kendala teknis atau kehadiran kegiatan. */
@Serializable
data class DayExemption(val tanggal: String, val jenis: String, val keterangan: String = "")

@Serializable
enum class PunchMode { IN, OUT }

@Serializable
data class Fix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val isMock: Boolean = false,
    val elapsedRealtimeMillis: Long = 0,
)
