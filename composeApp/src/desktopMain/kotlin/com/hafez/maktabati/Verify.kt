package com.hafez.maktabati

import kotlinx.coroutines.runBlocking
import java.io.File

fun main(args: Array<String>) {
    val dataDir = args.getOrNull(0) ?: "/tmp/maktabati-data"
    File(dataDir).mkdirs()
    val platform = DesktopPlatform(dataDir)
    val store = LibraryStore(platform)
    store.load()
    val importer = ImportService(platform, store)

    val rawSources = if (args.size > 1) args.drop(1) else listOf("/tmp/assets/law.pdf")
    // A directory argument is expanded, so file names with spaces or Arabic letters can be tested.
    val sources = rawSources.flatMap { p ->
        val f = File(p)
        if (f.isDirectory) f.listFiles()?.sortedBy { it.name }?.map { it.absolutePath } ?: emptyList() else listOf(p)
    }
    val incoming = File(dataDir, "incoming").apply { mkdirs() }
    val files = sources.filter { File(it).isFile }.map { src ->
        val target = File(incoming, "in" + System.currentTimeMillis().toString(36) + "-" + File(src).name)
        File(src).copyTo(target, overwrite = true)
        ImportedFile(displayName = File(src).name, path = target.absolutePath)
    }
    println("staged " + files.size + " files")

    val started = System.currentTimeMillis()
    val outcome = runBlocking { importer.importAll(files) }
    println("imported=" + outcome.added.size + " failed=" + outcome.failed + " in " + (System.currentTimeMillis() - started) + " ms")

    outcome.added.forEach { book ->
        println("BOOK id=" + book.id + " format=" + book.format + " pages=" + book.totalPages +
            " title=[" + book.title + "] author=[" + book.author + "] cover=" + book.coverFile + " size=" + book.sizeBytes)
    }

    outcome.added.filter { it.format == BookFormat.PDF }.forEach { book ->
        val doc = platform.pdfEngine().open(store.bookFile(book).toString())
        if (doc == null) {
            println("PDF OPEN FAILED")
            return@forEach
        }
        val t0 = System.currentTimeMillis()
        val image = doc.renderPage(0, 1080)
        val t1 = System.currentTimeMillis()
        println("PDF page0 render " + image?.width + "x" + image?.height + " in " + (t1 - t0) + " ms")
        val outline = doc.outline()
        println("PDF outline (" + outline.size + "): " + outline.take(6).map { it.title + "@" + it.page + "/L" + it.level })
        val text = doc.pageText(0)
        println("PDF page0 text len=" + text.length + " sample=[" + text.replace("\n", " ").take(70) + "]")
        val t2 = System.currentTimeMillis()
        for (i in 0 until minOf(5, doc.pageCount)) doc.renderPage(i, 1080)
        println("PDF 5 pages in " + (System.currentTimeMillis() - t2) + " ms")
        val t3 = System.currentTimeMillis()
        val big = doc.renderPage(0, 1620)
        println("PDF page0 at 1620px in " + (System.currentTimeMillis() - t3) + " ms (" + big?.width + "x" + big?.height + ")")
        doc.close()
    }

    outcome.added.filter { it.format == BookFormat.EPUB }.forEach { book ->
        val bytes = File(store.bookFile(book).toString()).readBytes()
        val epub = EpubParser.parse(bytes)
        println("EPUB chapters=" + epub?.chapters?.size + " toc=" + epub?.toc?.take(5)?.map { it.title + "@" + it.page })
        println("EPUB cover bytes=" + (epub?.coverBytes?.size ?: 0) + " firstBlocks=" + epub?.chapters?.firstOrNull()?.blocks?.take(3)?.map { it::class.simpleName })
        println("EPUB chapter titles=" + epub?.chapters?.map { it.title })
    }

    val first = outcome.added.firstOrNull()
    if (first != null) {
        store.savePosition(first.id, ReadingPosition(page = 2, chapterIndex = 1, chapterFraction = 0.5f, updatedAt = currentTimeMillis()))
        store.toggleBookmark(first, 2, 1, 0.5f, "اختبار")
        val reloaded = LibraryStore(platform).also { it.load() }
        val book = reloaded.state.value.books.firstOrNull { it.id == first.id }
        println("RELOAD position=" + book?.position + " bookmarks=" + reloaded.bookmarksFor(first.id).size + " percent=" + book?.percent)
        // This harness writes a made-up position to prove persistence; put the book back so the
        // data directory it ran against is not left claiming a book was read.
        store.savePosition(first.id, ReadingPosition())
        store.toggleBookmark(first, 2, 1, 0.5f, "اختبار")
        val cleaned = LibraryStore(platform).also { it.load() }.state.value.books.firstOrNull { it.id == first.id }
        println("RESTORED position=" + cleaned?.position + " opened=" + cleaned?.lastOpenedAt)
    }
    println("DONE")
}
