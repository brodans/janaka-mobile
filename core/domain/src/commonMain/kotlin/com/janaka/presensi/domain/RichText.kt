package com.janaka.presensi.domain

data class RichSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val link: String? = null,
)

enum class BlockKind {
    PARAGRAPH,
    HEADING,
    SUBHEADING,
    BULLET,
    NUMBER,
    QUOTE,
}

data class RichBlock(val kind: BlockKind, val spans: List<RichSpan>, val number: Int = 0) {
    val text: String
        get() = spans.joinToString("") { it.text }
}

/**
 * Pembaca HTML sederhana yang dihasilkan editor informasi Admin. Tag lain diabaikan, isinya tetap
 * tampil.
 */
object RichText {
    private val TOKEN = Regex("<(/?)([a-zA-Z0-9]+)([^>]*)>|([^<]+)|<")
    private val HREF = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private val ENTITY = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")
    private val NAMED =
        mapOf(
            "nbsp" to " ",
            "lt" to "<",
            "gt" to ">",
            "amp" to "&",
            "quot" to "\"",
            "apos" to "'",
            "ndash" to "–",
            "mdash" to "—",
            "hellip" to "…",
            "bull" to "•",
            "copy" to "©",
            "rsquo" to "’",
            "lsquo" to "‘",
            "ldquo" to "“",
            "rdquo" to "”",
        )

    fun decode(s: String): String =
        ENTITY.replace(s) { m ->
            val key = m.groupValues[1]
            when {
                key.startsWith("#x", true) -> key.drop(2).toIntOrNull(16)?.let(::codePoint)
                key.startsWith("#") -> key.drop(1).toIntOrNull()?.let(::codePoint)
                else -> NAMED[key.lowercase()]
            } ?: m.value
        }

    private fun codePoint(c: Int): String? =
        when (c) {
            in 1..0xD7FF,
            in 0xE000..0xFFFF -> c.toChar().toString()
            in 0x10000..0x10FFFF ->
                charArrayOf(
                        (0xD800 + ((c - 0x10000) shr 10)).toChar(),
                        (0xDC00 + ((c - 0x10000) and 0x3FF)).toChar(),
                    )
                    .concatToString()
            else -> null
        }

    fun parse(html: String): List<RichBlock> {
        val out = mutableListOf<RichBlock>()
        var spans = mutableListOf<RichSpan>()
        var kind = BlockKind.PARAGRAPH
        var number = 0
        val lists = mutableListOf<Int?>()
        var bold = 0
        var italic = 0
        var underline = 0
        var link: String? = null

        fun flush() {
            val trimmed = trim(spans)
            if (trimmed.isNotEmpty()) out += RichBlock(kind, trimmed, number)
            spans = mutableListOf()
        }
        for (m in TOKEN.findAll(html.replace("\r", ""))) {
            val tag = m.groupValues[2].lowercase()
            if (tag.isEmpty()) {
                val text = decode(m.value.replace(Regex("\\s+"), " "))
                if (text.isNotEmpty())
                    spans += RichSpan(text, bold > 0, italic > 0, underline > 0, link)
                continue
            }
            val closing = m.groupValues[1] == "/"
            when (tag) {
                "b",
                "strong" -> bold = (bold + if (closing) -1 else 1).coerceAtLeast(0)
                "i",
                "em" -> italic = (italic + if (closing) -1 else 1).coerceAtLeast(0)
                "u" -> underline = (underline + if (closing) -1 else 1).coerceAtLeast(0)
                "a" ->
                    link =
                        if (closing) null
                        else
                            HREF.find(m.groupValues[3])
                                ?.groupValues
                                ?.get(1)
                                ?.let(::decode)
                                ?.takeIf(::isSafe)
                "br" -> flush()
                "ul",
                "ol" -> {
                    flush()
                    if (closing) lists.removeLastOrNull() else lists += if (tag == "ol") 0 else null
                    kind = BlockKind.PARAGRAPH
                }
                "li" -> {
                    flush()
                    if (closing) kind = BlockKind.PARAGRAPH
                    else {
                        val at = lists.lastOrNull()
                        if (at == null) kind = BlockKind.BULLET
                        else {
                            number = at + 1
                            lists[lists.lastIndex] = number
                            kind = BlockKind.NUMBER
                        }
                    }
                }
                "h1",
                "h2" -> {
                    flush()
                    kind = if (closing) BlockKind.PARAGRAPH else BlockKind.HEADING
                }
                "h3",
                "h4" -> {
                    flush()
                    kind = if (closing) BlockKind.PARAGRAPH else BlockKind.SUBHEADING
                }
                "blockquote" -> {
                    flush()
                    kind = if (closing) BlockKind.PARAGRAPH else BlockKind.QUOTE
                }
                // Paragraf di dalam kutipan atau butir daftar tidak mengubah jenisnya.
                "p",
                "div" -> flush()
            }
        }
        flush()
        return out
    }

    fun isSafe(url: String): Boolean =
        Regex("^(https?://|mailto:|tel:)", RegexOption.IGNORE_CASE).containsMatchIn(url.trim())

    fun plain(html: String): String =
        parse(html).joinToString("\n") { b ->
            when (b.kind) {
                BlockKind.BULLET -> "• ${b.text}"
                BlockKind.NUMBER -> "${b.number}. ${b.text}"
                else -> b.text
            }
        }

    private fun trim(spans: List<RichSpan>): List<RichSpan> {
        val list = spans.toMutableList()
        while (list.isNotEmpty() && list.first().text.isBlank()) list.removeAt(0)
        while (list.isNotEmpty() && list.last().text.isBlank()) list.removeAt(list.lastIndex)
        if (list.isEmpty()) return list
        list[0] = list[0].copy(text = list[0].text.trimStart())
        list[list.lastIndex] = list.last().let { it.copy(text = it.text.trimEnd()) }
        return list
    }

    private val YOUTUBE =
        Regex(
            "(?:youtube(?:-nocookie)?\\.com/(?:watch\\?(?:.*&)?v=|shorts/|embed/|live/)|youtu\\.be/)([\\w-]{11})"
        )

    fun youtubeId(url: String): String? = YOUTUBE.find(url)?.groupValues?.get(1)

    fun linkLabel(url: String): String =
        when {
            youtubeId(url) != null -> "Tonton video"
            Regex("^https://(drive|docs)\\.google\\.com/").containsMatchIn(url) ->
                "Buka berkas Google Drive"
            url.substringBefore('?').endsWith(".pdf", true) -> "Buka PDF"
            else -> "Buka ${url.substringAfter("://").substringBefore('/').removePrefix("www.")}"
        }
}
