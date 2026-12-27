package com.hafez.maktabati

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

class LibraryStore(private val platform: Platform) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val fs = FileSystem.SYSTEM

    val root: Path = platform.dataDir.toPath()
    val booksDir: Path = root / "books"
    val coversDir: Path = root / "covers"
    val incomingDir: Path = root / "incoming"
    private val mainFile: Path = root / "library.json"
    private val backupFile: Path = root / "library.json.bak"
    private val tempFile: Path = root / "library.json.tmp"

    private val _state = MutableStateFlow(LibraryData())
    val state: StateFlow<LibraryData> = _state.asStateFlow()

    fun ensureDirs() {
        for (dir in listOf(root, booksDir, coversDir, incomingDir)) {
            try {
                if (!fs.exists(dir)) fs.createDirectories(dir)
            } catch (t: Throwable) {
                platform.log("mkdir failed: " + t.message)
            }
        }
    }

    fun load() {
        ensureDirs()
        val loaded = readFile(mainFile) ?: readFile(backupFile) ?: LibraryData()
        _state.value = loaded
        refreshRowOrder(loaded.books)
        refreshStages()
        refreshStages()
    }

    private fun readFile(path: Path): LibraryData? = try {
        if (!fs.exists(path)) null else json.decodeFromString(LibraryData.serializer(), fs.read(path) { readUtf8() })
    } catch (t: Throwable) {
        platform.log("library read failed: " + t.message)
        null
    }

    /** Writes a copy first, then swaps it in, so a crash never leaves a half-written library. */
    fun persist(data: LibraryData) {
        try {
            ensureDirs()
            val text = json.encodeToString(LibraryData.serializer(), data)
            fs.write(tempFile) { writeUtf8(text) }
            if (fs.exists(mainFile)) {
                try { fs.copy(mainFile, backupFile) } catch (t: Throwable) { platform.log("backup failed: " + t.message) }
            }
            fs.atomicMove(tempFile, mainFile)
        } catch (t: Throwable) {
            platform.log("library write failed: " + t.message)
        }
    }

    fun update(reorder: Boolean = true, block: (LibraryData) -> LibraryData) {
        val next = block(_state.value)
        _state.value = next
        if (reorder) {
            refreshRowOrder(next.books)
            refreshStages()
        }
        persist(next)
    }

    /**
     * Row order for the library, captured when the library loads or a book is imported.
     * Opening a book deliberately does NOT move it: the row must not re-sort under the
     * reader while the reader is up, or the book a person just tapped slides away.
     */
    private var rowOrder: List<String> = emptyList()

    fun orderIndex(id: String): Int {
        val i = rowOrder.indexOf(id)
        return if (i < 0) Int.MAX_VALUE else i
    }

    private fun refreshRowOrder(books: List<Book>) {
        rowOrder = books.sortedByDescending { it.lastOpenedAt }.map { it.id }
    }

    /**
     * Which row a book sits in, frozen until the next refreshStages(). Opening a book must
     * not move it out from under the finger, so the library asks here instead of asking the
     * book's live state. Refreshed when the library loads, when books are imported, and once
     * the reader has closed.
     */
    private var stageSnapshot: Map<String, Int> = emptyMap()

    fun stageOf(book: Book): Int = stageSnapshot[book.id] ?: liveStage(book)

    /** The book just closed takes the front of the row, so the row it joins shows it first
     *  and the cards already there shift along with it. */
    fun promoteToFront(id: String) {
        rowOrder = listOf(id) + rowOrder.filter { it != id }
    }

    fun refreshStages() {
        stageSnapshot = _state.value.books.associate { it.id to liveStage(it) }
    }

    private fun liveStage(book: Book): Int = when {
        book.inProgress -> 0
        book.finished -> 2
        else -> 1
    }

    fun bookFile(book: Book): Path = booksDir / book.fileName
    fun coverFile(book: Book): Path? = book.coverFile?.let { coversDir / it }

    fun addBook(book: Book) = update { it.copy(books = it.books + book) }

    fun setSetup(done: Boolean, halls: List<String>) = update { it.copy(setupDone = done, preferredHalls = halls) }

    fun updateBook(id: String, block: (Book) -> Book) = update { data ->
        data.copy(books = data.books.map { if (it.id == id) block(it) else it })
    }

    /** Writes where he is in the book. It never marks the book as opened: only opening does that. */
    fun savePosition(id: String, position: ReadingPosition) = updateBook(id) {
        it.copy(position = position)
    }

    /** Opening a book must not move it in the library, so this update leaves the row order alone. */
    fun markOpened(id: String) = update(reorder = false) { data ->
        data.copy(books = data.books.map { if (it.id == id) it.copy(lastOpenedAt = currentTimeMillis()) else it })
    }

    fun toggleFavorite(id: String) = updateBook(id) { it.copy(favorite = !it.favorite) }

    fun setShelf(bookId: String, shelfId: String, member: Boolean) = updateBook(bookId) { book ->
        val ids = book.shelfIds.toMutableList()
        if (member) { if (!ids.contains(shelfId)) ids.add(shelfId) } else ids.remove(shelfId)
        book.copy(shelfIds = ids)
    }

    fun deleteBook(id: String) {
        val book = _state.value.books.firstOrNull { it.id == id }
        if (book != null) {
            try { fs.delete(bookFile(book)) } catch (t: Throwable) { platform.log("delete book failed: " + t.message) }
            val cover = coverFile(book)
            if (cover != null) {
                try { if (fs.exists(cover)) fs.delete(cover) } catch (t: Throwable) { platform.log("delete cover failed: " + t.message) }
            }
        }
        update { data ->
            data.copy(
                books = data.books.filterNot { it.id == id },
                bookmarks = data.bookmarks.filterNot { it.bookId == id },
                notes = data.notes.filterNot { it.bookId == id }
            )
        }
    }

    fun addShelf(name: String): Shelf {
        val shelf = Shelf(
            id = "s" + currentTimeMillis().toString(36) + (0..999).random(),
            name = name.trim(),
            createdAt = currentTimeMillis(),
            order = _state.value.shelves.size
        )
        update { it.copy(shelves = it.shelves + shelf) }
        return shelf
    }

    fun renameShelf(id: String, name: String) = update { data ->
        data.copy(shelves = data.shelves.map { if (it.id == id) it.copy(name = name.trim()) else it })
    }

    fun deleteShelf(id: String) = update { data ->
        data.copy(
            shelves = data.shelves.filterNot { it.id == id },
            books = data.books.map { book ->
                if (book.shelfIds.contains(id)) book.copy(shelfIds = book.shelfIds - id) else book
            }
        )
    }

    fun toggleBookmark(book: Book, page: Int, chapterIndex: Int, chapterFraction: Float, label: String): Boolean {
        val existing = _state.value.bookmarks.firstOrNull {
            it.bookId == book.id && if (book.format == BookFormat.EPUB) it.chapterIndex == chapterIndex && kotlin.math.abs(it.chapterFraction - chapterFraction) < 0.02f else it.page == page
        }
        return if (existing != null) {
            update { it.copy(bookmarks = it.bookmarks.filterNot { b -> b.id == existing.id }) }
            false
        } else {
            val mark = Bookmark(
                id = "m" + currentTimeMillis().toString(36),
                bookId = book.id,
                page = page,
                chapterIndex = chapterIndex,
                chapterFraction = chapterFraction,
                label = label,
                createdAt = currentTimeMillis()
            )
            update { it.copy(bookmarks = it.bookmarks + mark) }
            true
        }
    }

    fun deleteBookmark(id: String) = update { data -> data.copy(bookmarks = data.bookmarks.filterNot { it.id == id }) }

    fun bookmarksFor(bookId: String): List<Bookmark> =
        _state.value.bookmarks.filter { it.bookId == bookId }.sortedBy { if (it.chapterIndex > 0) it.chapterIndex else it.page }

    fun addNote(note: Note) = update { it.copy(notes = it.notes + note) }
    fun deleteNote(id: String) = update { data -> data.copy(notes = data.notes.filterNot { it.id == id }) }
    fun notesFor(bookId: String): List<Note> = _state.value.notes.filter { it.bookId == bookId }
}
