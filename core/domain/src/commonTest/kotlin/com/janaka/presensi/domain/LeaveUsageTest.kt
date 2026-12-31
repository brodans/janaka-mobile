package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class LeaveUsageTest {
    private fun p(
        id: String,
        type: String,
        start: String,
        end: String,
        status: String = "APPROVED",
    ) = Permission(id, typeName = type, startDate = start, endDate = end, status = status)

    private val items =
        listOf(
            p("a", "Cuti", "2025-12-30", "2026-01-02"),
            p("b", "Cuti", "2026-03-02", "2026-03-03"),
            p("c", "Sakit", "2026-02-01", "2026-02-01"),
            p("d", "Cuti", "2026-05-01", "2026-05-09", "PENDING"),
        )

    @Test
    fun onlyApprovedDaysInsideTheYearCount() {
        assertEquals(listOf("Cuti" to 4, "Sakit" to 1), LeaveUsage.byType(items, 2026))
        assertEquals(listOf("Cuti" to 2), LeaveUsage.byType(items, 2025))
    }

    @Test
    fun upcomingIncludesTheRunningOne() {
        assertEquals(listOf("a", "c", "b"), LeaveUsage.upcoming(items, "2026-01-01").map { it.id })
    }
}
