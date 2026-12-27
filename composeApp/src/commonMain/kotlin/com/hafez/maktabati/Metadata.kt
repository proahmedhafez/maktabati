package com.hafez.maktabati

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Filling in a local book's details from the internet.
 *
 * The file speaks first: the importer has already taken the title, the author and the first
 * page from the file itself. This only runs for what the file could not supply, and it never
 * guesses. A match is accepted only when the record's title is the book's title after both are
 * reduced to the same form (letters only, no diacritics, no subtitle tail), and the author is
 * either the same person or written in another script. Everything else is left alone, so a
 * wrong cover or a wrong author can never be shown to fill a slot.
 */
@Serializable
private data class OlDoc(
    val title: String = "",
    @SerialName("author_name") val authorName: List<String> = emptyList(),
    @SerialName("cover_i") val coverId: Long = 0L
)

@Serializable
private data class OlResponse(val docs: List<OlDoc> = emptyList())

data class MatchCandidate(val title: String, val authors: List<String>, val coverId: String)

data class BookMatch(val title: String, val author: String, val coverId: String)

object MetadataMatch {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Arabic diacritics, tatweel and Quranic marks carry no meaning for a match. */
    private fun isSilent(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640' || c in '\u06D6'..'\u06ED'

    /** The form two titles are compared in: same letters, no marks, no punctuation, no case. */
    fun normalizeForMatch(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (c in raw) {
            when {
                isSilent(c) -> Unit
                c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> sb.append('ا')
                c == 'ى' -> sb.append('ي')
                c == 'ة' -> sb.append('ه')
                c == 'ؤ' -> sb.append('و')
                c == 'ئ' -> sb.append('ي')
                c.isLetterOrDigit() -> sb.append(c.lowercaseChar())
                else -> sb.append(' ')
            }
        }
        return sb.toString().split(' ').filter { it.isNotBlank() }.joinToString(" ")
    }

    /** A title without its subtitle tail or a trailing parenthetical: the part that names the book. */
    fun coreTitle(raw: String): String {
        var s = raw.trim()
        for (sep in listOf(" : ", " - ", ": ", " -", "، ", "؛ ")) {
            val i = s.indexOf(sep)
            if (i > 0) s = s.substring(0, i)
        }
        s = s.replace(Regex("\\s*\\([^)]*\\)\\s*$"), " ")
        return normalizeForMatch(s)
    }

    fun hasArabic(s: String): Boolean = s.any { it in '\u0600'..'\u06FF' }
    fun hasLatin(s: String): Boolean = s.any { (it in 'a'..'z') || (it in 'A'..'Z') }

    /**
     * The confidence test. Returns what may be taken from the record, or null when the
     * record is not certainly this book.
     */
    fun decide(bookTitle: String, bookAuthor: String, candidate: MatchCandidate): BookMatch? {
        val mine = coreTitle(bookTitle)
        val theirs = coreTitle(candidate.title)
        if (mine.isEmpty() || theirs.isEmpty() || mine != theirs) return null

        val author = bookAuthor.trim()
        val recordAuthor = candidate.authors.firstOrNull { it.isNotBlank() }.orEmpty()
        if (author.isBlank() || recordAuthor.isBlank()) {
            return BookMatch(candidate.title, if (author.isBlank()) recordAuthor else author, candidate.coverId)
        }
        val sameScript = (hasArabic(author) && hasArabic(recordAuthor)) || (hasLatin(author) && hasLatin(recordAuthor))
        if (!sameScript) {
            // A transliteration is not a disagreement: keep the author the book carries and
            // take only what the title established.
            return BookMatch(candidate.title, author, candidate.coverId)
        }
        val a = normalizeForMatch(author)
        val b = normalizeForMatch(recordAuthor)
        val agrees = a == b || a.contains(b) || b.contains(a) ||
            a.split(' ').filter { it.length > 2 }.any { it in b.split(' ') }
        return if (agrees) BookMatch(candidate.title, recordAuthor, candidate.coverId) else null
    }

    fun urlEncode(value: String): String {
        val sb = StringBuilder()
        for (byte in value.encodeToByteArray()) {
            val v = byte.toInt() and 0xFF
            val c = v.toChar()
            if (c.isLetterOrDigit() && v < 128 || c == '-' || c == '_' || c == '.' || c == '~') sb.append(c)
            else sb.append('%').append("0123456789ABCDEF"[v shr 4]).append("0123456789ABCDEF"[v and 0x0F])
        }
        return sb.toString()
    }

    suspend fun search(title: String): List<MatchCandidate> = withContext(Dispatchers.Default) {
        val url = "https://openlibrary.org/search.json?q=" + urlEncode(title) +
            "&limit=8&fields=title,author_name,cover_i"
        val body = httpGetText(url)
        val parsed = json.decodeFromString(OlResponse.serializer(), body)
        parsed.docs.map {
            MatchCandidate(
                title = it.title,
                authors = it.authorName,
                coverId = if (it.coverId > 0L) it.coverId.toString() else ""
            )
        }
    }

    /**
     * A book with no author of its own is the dangerous case: the same title can belong to
     * several different works (a children's book about the Declaration is not the Declaration).
     * So a title-only match is taken only when every exact-title record names the same author,
     * or when there is exactly one such record. Anything else stays unmatched.
     */
    fun pickMatch(bookTitle: String, bookAuthor: String, candidates: List<MatchCandidate>): BookMatch? {
        val matches = candidates.mapNotNull { decide(bookTitle, bookAuthor, it) }
        if (matches.isEmpty()) return null
        if (bookAuthor.isNotBlank()) return matches.first()
        val authors = matches.map { normalizeForMatch(it.author) }.filter { it.isNotBlank() }.distinct()
        return when {
            authors.size == 1 -> matches.first()
            authors.isEmpty() && matches.size == 1 -> matches.first()
            else -> null
        }
    }

    /**
     * Tries one book. Returns the book to store, or null when nothing should change
     * (already checked, an online book, or the lookup itself failed).
     */
    suspend fun enrich(platform: Platform, store: LibraryStore, book: Book): Book? {
        if (book.source != null) return null
        if (book.metaCheckedAt > 0L) return null
        val title = book.title.trim()
        if (title.isBlank()) return null
        val candidates = try {
            search(title)
        } catch (t: Throwable) {
            t.rethrowIfCancelled()
            platform.log("metadata lookup failed for " + title + ": " + t.message)
            return null
        }
        val match = pickMatch(book.title, book.author, candidates)
        if (match == null) {
            return book.copy(metaCheckedAt = currentTimeMillis(), metaSource = "none")
        }
        val coverName = match.coverId
            .let { RemoteCovers.openLibraryUrl(it) }
            ?.let { url -> RemoteCovers.attach(store.coversDir, book.id, url) }
        return book.copy(
            title = match.title,
            author = match.author,
            coverFile = coverName ?: book.coverFile,
            originalTitle = book.originalTitle.ifBlank { book.title },
            originalAuthor = book.originalAuthor.ifBlank { book.author },
            metaCheckedAt = currentTimeMillis(),
            metaSource = "openlibrary"
        )
    }

    /** Works through the books that have not been looked up yet, a few at a time. */
    suspend fun enrichPending(platform: Platform, store: LibraryStore, limit: Int = 8) {
        val pending = store.state.value.books
            .filter { it.source == null && it.metaCheckedAt == 0L && it.title.isNotBlank() }
            .take(limit)
        for (book in pending) {
            val updated = try {
                enrich(platform, store, book)
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                null
            } ?: continue
            store.updateBook(book.id) { updated }
        }
    }
}
