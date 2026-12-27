package com.hafez.maktabati

import kotlinx.serialization.Serializable

@Serializable
enum class BookFormat { PDF, EPUB, TXT, AUDIO }

@Serializable
data class ReadingPosition(
    val page: Int = 0,
    val chapterIndex: Int = 0,
    val chapterFraction: Float = 0f,
    val audioMs: Long = 0L,
    val updatedAt: Long = 0L
)


@Serializable
data class BookSource(
    val library: String = "",
    val path: String = "",
    val licence: String = "",
    val sourceUrl: String = "",
    val fetchedAt: Long = 0L,
    val attribution: String = ""
)

@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String = "",
    val format: BookFormat,
    val fileName: String,
    val coverFile: String? = null,
    val colorSeed: Int = 0,
    val totalPages: Int = 1,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val position: ReadingPosition = ReadingPosition(),
    val addedAt: Long = 0L,
    val lastOpenedAt: Long = 0L,
    val shelfIds: List<String> = emptyList(),
    val favorite: Boolean = false,
    val source: BookSource? = null,
    /** Scanned pages shown inverted. Off by default, per book. */
    val invertPages: Boolean = false,
    /** When the internet lookup for this book's details last ran. 0 = never tried. */
    val metaCheckedAt: Long = 0L,
    /** Where the details came from, e.g. "openlibrary". Empty when the file's own data stands. */
    val metaSource: String = "",
    /** The file's own title/author as imported, kept so a bad match can be undone. */
    val originalTitle: String = "",
    val originalAuthor: String = ""
) {
    val progress: Float
        get() {
            if (totalPages <= 0) return 0f
            val p = when (format) {
                BookFormat.AUDIO -> if (durationMs <= 0L) 0f else position.audioMs.toFloat() / durationMs.toFloat()
                BookFormat.EPUB, BookFormat.TXT ->
                    (position.chapterIndex + position.chapterFraction) / totalPages.toFloat()
                else -> (position.page + 1).toFloat() / totalPages.toFloat()
            }
            return p.coerceIn(0f, 1f)
        }

    val percent: Int get() = (progress * 100f).toInt()
    val started: Boolean get() = lastOpenedAt > 0L && (progress > 0f || position.page > 0 || position.chapterIndex > 0 || position.audioMs > 0L)
    val finished: Boolean get() = progress >= 0.999f
    val inProgress: Boolean get() = started && !finished
}

@Serializable
data class Shelf(
    val id: String,
    val name: String,
    val createdAt: Long = 0L,
    val order: Int = 0
)

@Serializable
data class Bookmark(
    val id: String,
    val bookId: String,
    val page: Int = 0,
    val chapterIndex: Int = 0,
    val chapterFraction: Float = 0f,
    val label: String = "",
    val createdAt: Long = 0L
)

@Serializable
data class Note(
    val id: String,
    val bookId: String,
    val page: Int = 0,
    val chapterIndex: Int = 0,
    val quote: String = "",
    val text: String = "",
    val createdAt: Long = 0L,
    val colorIndex: Int = 0
)

@Serializable
data class LibraryData(
    val version: Int = 1,
    val books: List<Book> = emptyList(),
    val shelves: List<Shelf> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val notes: List<Note> = emptyList(),
    val setupDone: Boolean = false,
    val preferredHalls: List<String> = emptyList()
)

data class TocEntry(val title: String, val page: Int, val level: Int = 0)
