package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilesTest {
    private val pdf = "https://res.cloudinary.com/x/image/upload/v1/janaka/izin/surat.pdf"

    @Test
    fun pdfIsRecognisedByContentAndAddress() {
        assertTrue(Files.isPdf("%PDF-1.7 isi".encodeToByteArray()))
        assertFalse(Files.isPdf(byteArrayOf(-1, -40, -1, -32, 0, 16)))
        assertFalse(Files.isPdf(ByteArray(0)))
        assertTrue(Files.isPdf(pdf))
        assertFalse(Files.isPdf(pdf.replace(".pdf", ".jpg")))
    }

    @Test
    fun pdfPageBecomesImage() {
        assertEquals(
            "https://res.cloudinary.com/x/image/upload/pg_2,w_1400,q_auto/v1/janaka/izin/surat.jpg",
            Files.pdfPage(pdf, 2, 1400),
        )
    }

    @Test
    fun onlyCloudinaryAddressesAreResized() {
        assertEquals("https://contoh.id/a.jpg", Files.thumb("https://contoh.id/a.jpg", 800))
        assertTrue("/c_limit,w_800,q_auto/v1/" in Files.thumb(pdf, 800))
    }

    @Test
    fun sizesAreReadable() {
        assertEquals("1 KB", Files.size(10))
        assertEquals("420 KB", Files.size(420 * 1024))
        assertEquals("1,5 MB", Files.size(1_572_864))
    }
}
