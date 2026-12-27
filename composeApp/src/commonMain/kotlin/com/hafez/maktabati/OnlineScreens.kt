package com.hafez.maktabati

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath

/** The API returns the licence note in Chinese; show it in Arabic. */
fun arabicLicence(book: OnlineBookDto): String {
    val raw = book.license
    return when {
        raw.contains("OpenITI") && raw.contains("BY-NC-SA") -> "CC BY-NC-SA 4.0 \u00B7 OpenITI"
        book.hall.contains("Wikisource") || raw.contains("BY-SA") -> "CC BY-SA / \u0645\u0644\u0643\u064A\u0629 \u0639\u0627\u0645\u0629 \u00B7 \u0648\u064A\u0643\u064A \u0645\u0635\u062F\u0631"
        raw.isBlank() -> "\u063A\u064A\u0631 \u0645\u062D\u062F\u062F"
        else -> raw
    }
}

/** Downloads a work into app storage and records where it came from. */
class OnlineDownloader(
    private val platform: Platform,
    private val store: LibraryStore,
    private val importer: ImportService
) {
    private val fs = FileSystem.SYSTEM

    suspend fun download(lib: String, book: OnlineBookDto, onProgress: (Float) -> Unit = {}): Book? = withContext(Dispatchers.Default) {
        val text = JicClient.bookTextWithProgress(book) { p -> onProgress(p) }
        if (text.isBlank()) return@withContext null
        val dir = platform.dataDir + "/incoming"
        fs.createDirectories(dir.toPath())
        // file names on disk stay ASCII: Arabic titles broke the import on JVMs whose
        // default charset is not UTF-8. The display name keeps the real title.
        val stem = "online-" + book.path.hashCode().toUInt().toString(16) + "-" + text.length
        val path = dir + "/" + stem + ".txt"
        fs.write(path.toPath()) { writeUtf8(text) }
        val display = (if (book.title.isBlank()) stem else book.title) + ".txt"
        val outcome = importer.importAll(listOf(ImportedFile(display, path)))
        val added = outcome.added.firstOrNull() ?: return@withContext null
        store.updateBook(added.id) { b ->
            b.copy(
                source = BookSource(
                    library = lib,
                    path = book.path,
                    licence = arabicLicence(book),
                    sourceUrl = book.textUrl,
                    fetchedAt = currentTimeMillis(),
                    attribution = book.source
                )
            )
        }
        added.copy(
            source = BookSource(
                library = lib,
                path = book.path,
                licence = arabicLicence(book),
                sourceUrl = book.textUrl,
                fetchedAt = currentTimeMillis(),
                attribution = book.source
            )
        )
    }
}
