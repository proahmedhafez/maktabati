package com.hafez.maktabati

import kotlinx.coroutines.runBlocking
import java.io.File

fun main() = runBlocking {
    val dataDir = "/tmp/makdata-online"
    File(dataDir).mkdirs()
    val platform = DesktopPlatform(dataDir)
    val store = LibraryStore(platform)
    store.load()
    val importer = ImportService(platform, store)

    val halls = JicClient.halls("ar")
    println("ar halls=" + halls.size + " works=" + halls.sumOf { it.works })
    val en = JicClient.halls("en")
    println("en halls=" + en.size + " works=" + en.sumOf { it.works })

    var browse = JicClient.browse("ar", "History & Biography/القرن 02 هـ")
    println("browse dirs=" + browse.dirs.size + " books=" + browse.books.size)
    var guard = 0
    while (browse.books.isEmpty() && browse.dirs.isNotEmpty() && guard < 4) {
        browse = JicClient.browse("ar", browse.dirs.first().path)
        guard++
    }
    println("leaf=[" + browse.path + "] books=" + browse.books.size)
    val book = browse.books.first()
    println("picked=[" + book.title + "] bytes=" + book.bytes + " source=" + book.source + " license=" + book.license.take(40))

    val t0 = System.currentTimeMillis()
    val added = OnlineDownloader(platform, store, importer).download("ar", book)
    val dt = System.currentTimeMillis() - t0
    println("downloaded=" + (added?.title ?: "FAILED") + " format=" + added?.format + " pages=" + added?.totalPages + " in " + dt + " ms")
    val persisted = added?.let { a -> store.state.value.books.firstOrNull { it.id == a.id } }
    println("persisted source=" + persisted?.source)
}
