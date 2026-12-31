package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class RecapCsvTest {
    @Test
    fun cellsAreQuotedAndFormulasDisarmed() {
        assertEquals("biasa", RecapCsv.cell("biasa"))
        assertEquals("\"a;\"\"b\"\"\"", RecapCsv.cell("a;\"b\""))
        assertEquals("'=1+1", RecapCsv.cell("=1+1"))
    }

    @Test
    fun everyDayBecomesOneRow() {
        val csv =
            RecapCsv.of(
                MonthRecap(
                    listOf(
                        DayRecap(
                            "2025-12-01",
                            DayStatus.HADIR,
                            null,
                            "07:55",
                            "16:00",
                            workMinutes = 485,
                            note = "Hadir",
                        )
                    )
                )
            )
        val lines = csv.trim().split("\r\n")
        assertEquals(2, lines.size)
        assertEquals("2025-12-01;Sen;;07:55;16:00;Hadir;0;0;485;Hadir", lines[1])
    }
}
