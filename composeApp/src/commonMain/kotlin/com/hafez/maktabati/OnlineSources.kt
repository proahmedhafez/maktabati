package com.hafez.maktabati

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One library a shelf reads from. lib is the JIC subdomain: "ar", "en". */
@Serializable
data class OnlineRef(val lib: String, val hall: String)

/** A shelf on the online library screen. Order and grouping are data, not code. */
data class OnlineShelf(
    val id: String,
    val title: String,
    val refs: List<OnlineRef>,
    val religious: Boolean = false
)

/** Verified totals: sum of /api/halls across the 15 JIC libraries. */
object LibraryTotals {
    const val works = 709257
    const val libraries = 15
}

object OnlineShelves {
    /** Ahmed's order: التاريخ، الفلسفة، العلوم first, then the rest, religious halls last. */
    val all: List<OnlineShelf> = listOf(
        OnlineShelf("history", "التاريخ", listOf(OnlineRef("ar", "History & Biography"), OnlineRef("en", "History & Biography"))),
        OnlineShelf("philosophy", "الفلسفة", listOf(OnlineRef("en", "Thought & Society"))),
        OnlineShelf("science", "العلوم", listOf(OnlineRef("ar", "Sciences & Miscellany"), OnlineRef("en", "Science & Arts"))),
        OnlineShelf("literature", "الأدب", listOf(OnlineRef("ar", "Literature & Poetry"), OnlineRef("en", "Fiction"), OnlineRef("en", "Poetry & Drama"), OnlineRef("en", "Essays & Periodicals"))),
        OnlineShelf("language", "اللغة والمعاجم", listOf(OnlineRef("ar", "Language & Lexicon"))),
        OnlineShelf("modern", "العربية الحديثة", listOf(OnlineRef("ar", "Modern Arabic"))),
        OnlineShelf("wikisource", "ويكي مصدر", listOf(OnlineRef("ar", "Wikisource"))),
        OnlineShelf("oldprints", "المطبوعات القديمة", listOf(OnlineRef("en", "Early Printed Books"), OnlineRef("en", "Eighteenth Century"), OnlineRef("en", "Old & Middle English"), OnlineRef("en", "Documents & Records"))),
        OnlineShelf("quran", "القرآن والتفسير", listOf(OnlineRef("ar", "Quran & Tafsir")), religious = true),
        OnlineShelf("hadith", "الحديث", listOf(OnlineRef("ar", "Hadith")), religious = true),
        OnlineShelf("fiqh", "الفقه والأصول", listOf(OnlineRef("ar", "Fiqh & Usul")), religious = true),
        OnlineShelf("creed", "العقيدة وعلم الكلام", listOf(OnlineRef("ar", "Creed & Theology")), religious = true),
        OnlineShelf("sufism", "التصوف والأخلاق", listOf(OnlineRef("ar", "Sufism & Ethics")), religious = true),
        OnlineShelf("bible", "الكتاب المقدس", listOf(OnlineRef("ar", "Bible (Van Dyck)")), religious = true)
    )
}

@Serializable
data class HallDto(val hall: String = "", val works: Int = 0, val bytes: Long = 0)

@Serializable
data class HallsDto(val halls: List<HallDto> = emptyList())

@Serializable
data class DirDto(val name: String = "", val path: String = "", val works: Int = 0, val bytes: Long = 0)

@Serializable
data class OnlineBookDto(
    val path: String = "",
    val hall: String = "",
    val dir: String = "",
    val title: String = "",
    val bytes: Long = 0,
    @SerialName("source_id") val sourceId: String = "",
    val source: String = "",
    val language: String = "",
    val license: String = "",
    @SerialName("text_url") val textUrl: String = ""
)

@Serializable
data class BrowseDto(
    val path: String = "",
    val hall: String = "",
    val dirs: List<DirDto> = emptyList(),
    val books: List<OnlineBookDto> = emptyList()
)

/** Thin client over the JIC library API (keyless, CORS-open, documented at /api). */
object JicClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun base(lib: String): String = "https://" + lib + ".jic.io"

    private fun encodeSegment(s: String): String {
        val bytes = s.encodeToByteArray()
        val sb = StringBuilder()
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val c = v.toChar()
            if (c.isLetterOrDigit() && v < 128 || c == '-' || c == '_' || c == '.' || c == '~') {
                sb.append(c)
            } else {
                sb.append('%').append(HEX[v shr 4]).append(HEX[v and 0x0F])
            }
        }
        return sb.toString()
    }

    private val HEX = "0123456789ABCDEF".toCharArray()

    fun encodePath(path: String): String = path.split('/').joinToString("/") { encodeSegment(it) }

    suspend fun halls(lib: String): List<HallDto> {
        val body = httpGetText(base(lib) + "/api/halls")
        return json.decodeFromString(HallsDto.serializer(), body).halls
    }

    suspend fun browse(lib: String, path: String): BrowseDto {
        val url = base(lib) + "/api/browse/" + encodePath(path)
        val body = httpGetText(url)
        return json.decodeFromString(BrowseDto.serializer(), body)
    }

    suspend fun bookTextWithProgress(book: OnlineBookDto, onProgress: (Float) -> Unit): String {
        val url = if (book.textUrl.isNotBlank()) book.textUrl else base("ar") + "/t/" + encodePath(book.path)
        return String(httpDownloadWithProgress(url, onProgress), Charsets.UTF_8)
    }

    suspend fun bookText(book: OnlineBookDto): String {
        val url = if (book.textUrl.isNotBlank()) book.textUrl else base("ar") + "/t/" + encodePath(book.path)
        return httpGetText(url)
    }
}
