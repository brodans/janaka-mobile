package com.janaka.presensi.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RichTextTest {
    @Test
    fun readsHeadingsListsAndInlineStyles() {
        val b =
            RichText.parse(
                "<h2>Judul</h2><p>Isi <b>tebal</b> &amp; biasa</p><ol><li>Satu</li><li>Dua</li></ol><ul><li><p>Titik</p></li></ul>"
            )
        assertEquals(
            listOf(
                BlockKind.HEADING,
                BlockKind.PARAGRAPH,
                BlockKind.NUMBER,
                BlockKind.NUMBER,
                BlockKind.BULLET,
            ),
            b.map { it.kind },
        )
        assertEquals("Isi tebal & biasa", b[1].text)
        assertTrue(b[1].spans[1].bold)
        assertEquals(2, b[3].number)
    }

    @Test
    fun unsafeLinksLoseTheirTarget() {
        val b =
            RichText.parse(
                "<a href=\"javascript:alert(1)\">x</a> <a href='https://contoh.id/a?b=1&amp;c=2'>y</a>"
            )
        assertNull(b[0].spans.first().link)
        assertEquals("https://contoh.id/a?b=1&c=2", b[0].spans.last().link)
    }

    @Test
    fun brokenHtmlStillShowsText() {
        assertEquals("a < b tebal", RichText.plain("a < b <b>tebal"))
        assertEquals("", RichText.plain("<p> </p><br>"))
        assertEquals("😀 &takdikenal;", RichText.plain("&#x1F600; &takdikenal;"))
    }

    @Test
    fun recognisesVideoLinks() {
        assertEquals("dQw4w9WgXcQ", RichText.youtubeId("https://youtu.be/dQw4w9WgXcQ?t=3"))
        assertEquals("Buka contoh.id", RichText.linkLabel("https://www.contoh.id/halaman"))
    }
}
