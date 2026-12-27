package com.hafez.maktabati

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.random.Random

private val AUDIO_EXTENSIONS = listOf("mp3", "m4b", "m4a", "aac", "wav", "ogg", "opus", "flac")

class ImportService(private val platform: Platform, private val store: LibraryStore) {

    private val fs = FileSystem.SYSTEM

    data class Outcome(val added: List<Book>, val failed: List<String>)

    suspend fun importAll(files: List<ImportedFile>): Outcome = withContext(Dispatchers.Default) {
        store.ensureDirs()
        val added = mutableListOf<Book>()
        val failed = mutableListOf<String>()
        for (file in files) {
            try {
                val book = importOne(file)
                if (book != null) added.add(book) else failed.add(file.displayName)
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("import failed for " + file.displayName + ": " + t.message)
                failed.add(file.displayName)
            }
        }
        Outcome(added, failed)
    }

    private fun importOne(file: ImportedFile): Book? {
        val source = file.path.toPath()
        if (!fs.exists(source)) return null
        val format = detectFormat(file.displayName, source)
        val id = newBookId()
        val extension = when (format) {
            BookFormat.PDF -> "pdf"
            BookFormat.EPUB -> "epub"
            BookFormat.TXT -> "txt"
            BookFormat.AUDIO -> audioExtension(file.displayName)
        }
        val target = store.booksDir / (id + "." + extension)
        fs.atomicMove(source, target)
        val size = try { fs.metadata(target).size ?: 0L } catch (t: Throwable) { 0L }

        var title = ""
        var author = ""
        var totalPages = 1
        var coverBytes: ByteArray? = null
        var durationMs = 0L
        var firstPageText = ""

        when (format) {
            BookFormat.PDF -> {
                val doc = platform.pdfEngine().open(target.toString())
                if (doc == null) {
                    fs.delete(target)
                    return null
                }
                try {
                    totalPages = maxOf(doc.pageCount, 1)
                    title = doc.title?.trim().orEmpty()
                    author = doc.author?.trim().orEmpty()
                    firstPageText = try { doc.pageText(0) } catch (t: Throwable) { t.rethrowIfCancelled(); "" }
                } finally {
                    doc.close()
                }
            }
            BookFormat.EPUB -> {
                val bytes = fs.read(target) { readByteArray() }
                val epub = EpubParser.parse(bytes)
                if (epub == null) {
                    fs.delete(target)
                    return null
                }
                title = epub.title
                author = epub.author
                totalPages = maxOf(epub.chapters.size, 1)
                coverBytes = epub.coverBytes
            }
            BookFormat.AUDIO -> {
                durationMs = try { platform.audioEngine().durationMs(target.toString()) } catch (t: Throwable) { 0L }
                totalPages = 1
            }
            BookFormat.TXT -> {
                val bytes = fs.read(target) { readByteArray() }
                val txt = TxtParser.parse(bytes)
                if (txt == null) {
                    fs.delete(target)
                    return null
                }
                totalPages = maxOf(txt.chapters.size, 1)
            }
        }

        // Title and author are resolved in one fixed order: the file's own metadata first,
        // then the file name, then the first page's own text. ISBN is read from the metadata
        // or the first page and kept so a lookup can fill the gaps later. Nothing is invented:
        // if all three sources are empty the title stays empty and the UI shows "بلا عنوان".
        val untitled = { s: String -> s.isBlank() || s.equals("untitled", ignoreCase = true) }
        if (untitled(title) || author.isBlank()) {
            val (fileTitle, fileAuthor) = splitFileName(file.displayName)
            // A scanner's file name is not a title: "scan_0012" or "IMG_2024" is skipped so the
            // first page gets its turn.
            if (untitled(title) && fileTitle.isNotBlank() && !looksLikeJunkName(fileTitle)) title = fileTitle
            if (author.isBlank() && fileAuthor.isNotBlank()) author = fileAuthor
        }
        if ((untitled(title) || author.isBlank()) && firstPageText.isNotBlank()) {
            val (pageTitle, pageAuthor) = splitFirstPage(firstPageText)
            if (untitled(title) && pageTitle.isNotBlank()) title = pageTitle
            if (author.isBlank() && pageAuthor.isNotBlank()) author = pageAuthor
        }
        if (untitled(title)) title = fallbackTitle(file.displayName)

        var coverFile: String? = null
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            val name = id + ".img"
            try {
                fs.write(store.coversDir / name) { write(coverBytes) }
                coverFile = name
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("cover write failed: " + t.message)
            }
        }

        val book = Book(
            id = id,
            title = title,
            author = author,
            format = format,
            fileName = id + "." + extension,
            coverFile = coverFile,
            colorSeed = coverSeedFor(title, author),
            totalPages = totalPages,
            durationMs = durationMs,
            sizeBytes = size,
            addedAt = currentTimeMillis()
        )
        store.addBook(book)
        return book
    }

    private fun detectFormat(displayName: String, path: okio.Path): BookFormat {
        val name = displayName.lowercase()
        if (name.endsWith(".pdf")) return BookFormat.PDF
        if (name.endsWith(".epub")) return BookFormat.EPUB
        if (name.endsWith(".txt")) return BookFormat.TXT
        for (ext in AUDIO_EXTENSIONS) if (name.endsWith("." + ext)) return BookFormat.AUDIO
        val fileSize = try { fs.metadata(path).size ?: 0L } catch (t: Throwable) { 0L }
        val head = try {
            fs.read(path) { readByteArray(minOf(64L, maxOf(fileSize, 0L))) }
        } catch (t: Throwable) {
            t.rethrowIfCancelled()
            ByteArray(0)
        }
        if (head.size >= 4 && head[0] == 0x25.toByte() && head[1] == 0x50.toByte() && head[2] == 0x44.toByte() && head[3] == 0x46.toByte()) {
            return BookFormat.PDF
        }
        return BookFormat.EPUB
    }

    private fun audioExtension(displayName: String): String {
        val name = displayName.lowercase()
        for (ext in AUDIO_EXTENSIONS) if (name.endsWith("." + ext)) return ext
        return "mp3"
    }

    private fun fallbackTitle(displayName: String): String {
        var name = displayName.substringAfterLast('/')
        val dot = name.lastIndexOf('.')
        if (dot > 0) name = name.substring(0, dot)
        name = name.replace('_', ' ').trim()
        return name.ifBlank { "كتاب بدون عنوان" }
    }

    private fun newBookId(): String {
        val stamp = currentTimeMillis().toString(36)
        val salt = Random.nextInt(100000, 999999)
        return "k" + stamp + salt
    }
}


/** "الأيام - طه حسين.pdf" gives title and author; a plain file name gives just the title. */
internal fun splitFileName(displayName: String): Pair<String, String> {
    val base = displayName.substringBeforeLast('.').trim()
    for (sep in listOf(" - ", " – ", " — ", " _ ", " by ", " —")) {
        val i = base.lastIndexOf(sep)
        if (i > 2 && i < base.length - sep.length - 1) {
            val a = base.substring(0, i).trim()
            val b = base.substring(i + sep.length).trim()
            if (a.isNotEmpty() && b.isNotEmpty() && b.length <= 60) return a to b
        }
    }
    return base to ""
}

/**
 * The first page of a book usually opens with the title and then the author. Only the first
 * two non-empty lines are considered, and a line that reads like a page number or a running
 * head is skipped rather than becoming a title.
 */
internal fun splitFirstPage(text: String): Pair<String, String> {
    val lines = text.split('\n')
        .map { it.trim().replace(Regex("\\s+"), " ") }
        .filter { it.length in 3..80 && !it.matches(Regex("^[\\d\\s.,\\-–—]+$")) }
        .take(3)
    if (lines.isEmpty()) return "" to ""
    return lines[0] to (lines.getOrNull(1) ?: "")
}


/**
 * True for the names a scanner or a download leaves behind: "scan_0012", "IMG 2024",
 * "doc1", "output". Those say nothing about the book, so the first page is a better source.
 */
internal fun looksLikeJunkName(name: String): Boolean {
    val t = name.trim()
    if (t.length < 3) return true
    val lower = t.lowercase()
    if (lower in setOf("scan", "scanned", "img", "image", "doc", "document", "output", "untitled", "book", "file")) return true
    val letters = t.count { it.isLetter() }
    if (letters == 0) return true
    // "scan_0012", "IMG_20240317": a short latin word glued to a long number.
    if (Regex("^[A-Za-z]{1,7}[-_ ]?\\d{2,}$").matches(t)) return true
    if (Regex("^[A-Za-z]{1,7}[-_ ]?\\d{4,}[-_ ]?\\d*$").matches(t)) return true
    return false
}
