package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Angka di HP harus sama dengan hasil `hitung.ts` JANAKA-Admin. Lihat tools/acuan-admin.mts. */
class AdminParityTest {
    private operator fun JsonElement.get(key: String): JsonElement = jsonObject.getValue(key)

    private val JsonElement.text
        get() = jsonPrimitive.content

    private fun JsonElement.list() = jsonArray.toList()

    private fun JsonElement.tiers() =
        list().map {
            Tier(
                it["sampai"].takeIf { v -> v != JsonNull }?.jsonPrimitive?.int,
                it["persen"].jsonPrimitive.double,
            )
        }

    private fun JsonElement.toShift() =
        Shift(
            this["id"].text,
            this["name"].text,
            this["startTime"].text,
            this["endTime"].text,
            this["daysOfWeek"].list().map { it.jsonPrimitive.int },
            this["lateThresholdMinutes"].jsonPrimitive.int,
            this["earlyLeaveThresholdMinutes"].jsonPrimitive.int,
            jsonObject["pulangHariBerikutnya"]?.jsonPrimitive?.boolean == true,
            effectiveMinutes = Performance.parseEffective(this["weh"].text),
        )

    @Test
    fun sameNumbersAsAdmin() {
        val root =
            Json.parseToJsonElement(
                checkNotNull(javaClass.getResource("/acuan-admin.json")).readText()
            )
        val shifts = root["shifts"].list().map { it.toShift() }.associateBy { it.id }
        val categories = root["categories"].jsonObject.mapValues { it.value.text }
        val cases = root["cases"].list()
        assertTrue(cases.size >= 60)
        cases.forEach { check(it, shifts, categories) }
    }

    private fun check(c: JsonElement, shifts: Map<String, Shift>, categories: Map<String, String>) {
        val id = "kasus ${c["id"].text}"
        val month = c["month"].text
        val schedule =
            ScheduleData(
                shifts = shifts,
                roleDays =
                    (c["role"] as? JsonObject)?.map { (k, v) -> k.toInt() to v.text }?.toMap(),
                rosterTypes =
                    listOf(
                            RosterType("kerja", "Kerja", false, "pagi"),
                            RosterType("malam", "Malam", false, "malam"),
                            RosterType("libur", "Lepas", true),
                        )
                        .associateBy { it.id },
                roster = c["roster"].jsonObject.map { (k, v) -> "$month-$k" to v.text }.toMap(),
                holidays = c["holidays"].jsonObject.mapValues { it.value.text },
                defaultShiftId = c["shiftId"].text,
            )
        val rows =
            c["rows"].jsonObject.mapValues { (day, v) ->
                Attendance(day, day, v["in"].text, v["out"].text)
            }
        val leave =
            c["izin"].list().mapIndexed { i, p ->
                Permission(
                    "$i",
                    p["permissionTypeId"].text,
                    p["permissionTypeName"].text,
                    p["startDate"].text,
                    p["endDate"].text,
                    status = "APPROVED",
                )
            }
        val exemptions =
            c["exemptions"].list().map { e ->
                val (day, kind) = (e as JsonArray).map { it.text }
                DayExemption(day, kind)
            }
        val tasks =
            c["tasks"].list().mapIndexed { i, t ->
                WorkTask(
                    "$i",
                    t["tglMulai"].text.take(10),
                    title = t["tugas"].text,
                    start = t["tglMulai"].text,
                    end = t["tglSelesai"].text,
                    status = "APPROVED",
                )
            }
        val tariff = c["tarif"]
        val rules =
            PerformanceRules(
                Tariff(
                    tariff["telat"].tiers(),
                    tariff["pulangCepat"].tiers(),
                    tariff["tanpaPulang"].jsonPrimitive.double,
                    tariff["alpa"].jsonPrimitive.double,
                    tariff["izin"].jsonObject.mapValues { it.value.jsonPrimitive.double },
                    tariff["iwp"].jsonPrimitive.double,
                    tariff["bpjs"].jsonPrimitive.double,
                ),
                c["cuti"].jsonObject.mapValues { it.value.jsonPrimitive.double },
                categories,
                c["skp"].jsonPrimitive.double,
                mapOf(month.takeLast(2) to c["hukuman"].jsonPrimitive.double),
                Allowance(
                    c["besaran"]["bk"].jsonPrimitive.long,
                    c["besaran"]["pk"].jsonPrimitive.long,
                ),
                c["pajak"].jsonPrimitive.double,
            )

        val recap =
            Recap.month(month, schedule, rows, leave, exemptions, c["now"].jsonPrimitive.long)
        val result = Performance.month(month, recap, tasks, rules)
        val expected = c["expect"]
        fun numbers(key: String) = expected[key].list().map { it.jsonPrimitive.double }

        assertEquals(
            expected["days"].list().map { it.text },
            recap.days.map {
                "${it.status} ${it.late} ${it.early} ${if (it.missingCheckOut) 1 else 0}"
            },
            "$id: status harian",
        )
        assertEquals(
            expected["minutes"].list().map { it.text },
            result.productivity.days.map { "${it.minutes}/${it.target}" },
            "$id: menit produktif",
        )
        val d = result.discipline
        val discipline =
            listOf(
                d.late,
                d.early,
                d.leave,
                d.absent,
                d.annualLeave,
                d.attendance,
                d.skpPart,
                d.total,
            )
        numbers("discipline").zip(discipline).forEachIndexed { i, (a, b) ->
            assertEquals(a, b, 0.001, "$id: disiplin ke-$i")
        }
        assertEquals(
            expected["productivity"].jsonPrimitive.double,
            result.productivity.percent,
            0.001,
            "$id: produktivitas",
        )
        assertEquals(expected["total"].jsonPrimitive.double, result.total, 0.001, "$id: total")
        val t = checkNotNull(result.tpp)
        assertEquals(
            numbers("tpp").map { it.toLong() },
            listOf(t.workload, t.achievement, t.tax, t.iwp, t.bpjs, t.net),
            "$id: TPP",
        )
    }
}
