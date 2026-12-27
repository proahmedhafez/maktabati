package com.hafez.maktabati

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** One catalogue book, with the library it came from (the catalogue keeps two libraries). */
data class EbookRef(val lib: String, val book: OnlineBookDto)

/**
 * The folder a browse result points at, named relative to where we stand.
 *
 * The old screen stripped only the hall's own name, so one level down it repeated the
 * segment it was already standing in ("History & Biography/القرن 02 هـ/القرن 02 هـ/…") and the
 * catalogue answered 404. Stripping the full path we are standing in is what makes the third
 * level reachable.
 */
fun relativeDirName(dirPath: String, currentFullPath: String): String {
    val trimmedDir = dirPath.trim('/')
    val trimmedCur = currentFullPath.trim('/')
    val rest = if (trimmedCur.isNotEmpty() && trimmedDir.startsWith(trimmedCur)) {
        trimmedDir.removePrefix(trimmedCur).trim('/')
    } else {
        trimmedDir
    }
    val name = rest.split('/').filter { it.isNotBlank() }.joinToString("/")
    return name
}

/** The author line a catalogue book carries: its folder, unless the folder names an era. */
fun onlineAuthor(book: OnlineBookDto): String {
    val dir = book.dir.trim()
    if (dir.isEmpty()) return ""
    if (dir.startsWith("القرن")) return ""
    if (dir == "undated" || dir == "بل تاريخ") return ""
    if (dir.equals(book.hall, ignoreCase = true)) return ""
    return dir
}

/** Covers for the hall shelves: a few real books from each hall, resolved once per session. */
object HallPreviews {
    private val cache = mutableMapOf<String, List<EbookRef>>()

    fun cached(shelfId: String): List<EbookRef>? = cache[shelfId]

    suspend fun covers(platform: Platform, shelf: OnlineShelf): List<EbookRef> {
        cache[shelf.id]?.let { return it }
        val out = mutableListOf<EbookRef>()
        for (ref in shelf.refs) {
            if (out.size >= 5) break
            try {
                var path = ref.hall
                var data = JicClient.browse(ref.lib, path)
                var depth = 0
                while (data.books.isEmpty() && depth < 2) {
                    val next = data.dirs.firstOrNull { it.works > 0 } ?: break
                    path = next.path
                    data = JicClient.browse(ref.lib, path)
                    depth++
                }
                data.books.take(5 - out.size).forEach { out.add(EbookRef(ref.lib, it)) }
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("preview failed " + shelf.id + ": " + t.message)
            }
        }
        cache[shelf.id] = out
        return out
    }
}

private fun coverUrlFor(book: OnlineBookDto): String? = RemoteCovers.gutenbergUrl(book.sourceId)

private fun seedFor(book: OnlineBookDto): Int = coverSeedFor(book.title, onlineAuthor(book))

@Composable
fun EbookHeader(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(Ink.glassFill, RoundedCornerShape(19.dp))
                .border(1.dp, Ink.glassBorder, RoundedCornerShape(19.dp))
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.ArrowForward, "رجوع", tint = Ink.textPrimary, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Ink.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = Ink.textFaint, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(50.dp))
    }
}

/**
 * The section itself: every hall is a shelf, in the same glass and plank language as the
 * shelves the library already uses. Real jackets stand facing out on the plank, the hall's
 * name under it, and the count as one chip in one format.
 */
@Composable
fun EbookShelvesScreen(
    platform: Platform,
    store: LibraryStore,
    onBack: () -> Unit,
    onOpenShelf: (String) -> Unit
) {
    var hallCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var total by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        val counts = mutableMapOf<String, Int>()
        var sum = 0
        for (lib in listOf("ar", "en")) {
            try {
                for (hall in JicClient.halls(lib)) {
                    counts[lib + "|" + hall.hall] = hall.works
                }
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("halls failed " + lib + ": " + t.message)
            }
        }
        hallCounts = counts
        total = counts.values.sum()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp)
    ) {
        item {
            EbookHeader(
                title = "المكتبة الإلكترونية",
                subtitle = if (total > 0) total.groupedAr() + " كتابًا للتحميل · عربي وإنجليزي" else "عربي وإنجليزي",
                onBack = onBack
            )
        }
        item {
            Text(
                text = "الأقسام · افتح رفًّا لتصل إلى كتبه",
                color = Ink.textFaint,
                fontSize = 9.5.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }
        items(OnlineShelves.all.size) { index ->
            val shelf = OnlineShelves.all[index]
            val count = shelf.refs.sumOf { hallCounts[it.lib + "|" + it.hall] ?: 0 }
            EbookShelfCard(
                shelf = shelf,
                count = count,
                platform = platform,
                store = store,
                onOpen = { onOpenShelf(shelf.id) }
            )
        }
    }
}

@Composable
private fun EbookShelfCard(
    shelf: OnlineShelf,
    count: Int,
    platform: Platform,
    store: LibraryStore,
    onOpen: () -> Unit
) {
    var covers by remember(shelf.id) { mutableStateOf(HallPreviews.cached(shelf.id) ?: emptyList()) }
    LaunchedEffect(shelf.id) {
        if (covers.isEmpty()) covers = HallPreviews.covers(platform, shelf)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 7.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x08FFFFFF))),
                RoundedCornerShape(22.dp)
            )
            .border(1.dp, Ink.glassBorder, RoundedCornerShape(22.dp))
            .clickable { onOpen() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(104.dp)) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                val shown = covers.take(5)
                if (shown.isEmpty()) {
                    // Nothing yet from the catalogue: the shelf still reads as a shelf.
                    repeat(5) { i ->
                        Box(
                            Modifier
                                .width((52 + (i % 3) * 4).dp)
                                .height((78 + (i % 4) * 5).dp)
                                .background(Color(0x0FFFFFFF), RoundedCornerShape(3.dp))
                        )
                    }
                } else {
                    shown.forEachIndexed { i, ref ->
                        val h = (78 + (i % 4) * 6).dp
                        val w = h * 0.68f
                        OnlineCover(
                            title = ref.book.title,
                            author = onlineAuthor(ref.book),
                            seed = seedFor(ref.book),
                            coverUrl = coverUrlFor(ref.book),
                            store = store,
                            modifier = Modifier
                                .width(w)
                                .height(h)
                                .background(Color(0x22000000), RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(
                    Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x1FFFFFFF), Color(0x33000000))),
                    RoundedCornerShape(5.dp)
                )
        )
        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = shelf.title,
                color = Ink.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .background(Ink.glassFillStrong, RoundedCornerShape(20.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (count > 0) count.groupedAr() else "—",
                    color = Ink.textSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}

/**
 * One hall, opened: pills across the top for its divisions, then the books themselves as
 * covers. A folder inside opens the same way, and the path grows by the folder's own name.
 */
@Composable
fun EbookHallScreen(
    shelf: OnlineShelf,
    platform: Platform,
    store: LibraryStore,
    importer: ImportService,
    onBack: () -> Unit,
    onDownloaded: (Book) -> Unit
) {
    val scope = rememberCoroutineScope()
    val downloader = remember { OnlineDownloader(platform, store, importer) }

    var path by remember(shelf.id) { mutableStateOf(listOf<String>()) }
    var pills by remember(shelf.id) { mutableStateOf(listOf<String>()) }
    var merged by remember(shelf.id) { mutableStateOf<List<Pair<String, BrowseDto>>>(emptyList()) }
    var loading by remember(shelf.id) { mutableStateOf(true) }
    var message by remember(shelf.id) { mutableStateOf("") }
    var busyPath by remember(shelf.id) { mutableStateOf("") }
    var progress by remember(shelf.id) { mutableStateOf(0f) }
    var sheet by remember(shelf.id) { mutableStateOf<EbookRef?>(null) }
    var preview by remember(shelf.id) { mutableStateOf<Pair<EbookRef, String>?>(null) }
    var previewLoading by remember(shelf.id) { mutableStateOf(false) }

    fun fullPathFor(lib: String): String {
        val hall = shelf.refs.firstOrNull { it.lib == lib }?.hall ?: shelf.refs.first().hall
        return if (path.isEmpty()) hall else hall + "/" + path.joinToString("/")
    }

    LaunchedEffect(shelf.id) {
        val first = shelf.refs.firstOrNull() ?: return@LaunchedEffect
        try {
            pills = JicClient.browse(first.lib, first.hall).dirs.map { it.name }.take(10)
        } catch (t: Throwable) {
            t.rethrowIfCancelled()
            platform.log("pills failed: " + t.message)
        }
    }

    LaunchedEffect(path) {
        loading = true
        val out = mutableListOf<Pair<String, BrowseDto>>()
        for (ref in shelf.refs) {
            val full = if (path.isEmpty()) ref.hall else ref.hall + "/" + path.joinToString("/")
            try {
                out.add(ref.lib to JicClient.browse(ref.lib, full))
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("browse failed " + ref.lib + " " + full + ": " + t.message)
            }
        }
        merged = out
        loading = false
    }

    fun startDownload(ref: EbookRef) {
        if (busyPath.isNotEmpty()) return
        busyPath = ref.book.path
        progress = 0f
        sheet = null
        scope.launch {
            val added = try {
                downloader.download(ref.lib, ref.book) { p -> progress = p }
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("download failed: " + t.message)
                null
            }
            busyPath = ""
            if (added != null) {
                message = "أُضيف إلى مكتبتك: " + added.title
                onDownloaded(added)
            } else {
                message = "تعذّر تحميل هذا الكتاب. جرّب كتابًا آخر."
            }
        }
    }

    fun startPreview(ref: EbookRef) {
        sheet = null
        previewLoading = true
        preview = ref to ""
        scope.launch {
            val text = try {
                JicClient.bookText(ref.book)
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                platform.log("preview failed: " + t.message)
                ""
            }
            preview = ref to text.take(14000)
            previewLoading = false
        }
    }

    val folders = merged.flatMap { (lib, data) ->
        data.dirs.map { lib to it }
    }
    val books = merged.flatMap { (lib, data) ->
        data.books.map { EbookRef(lib, it) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            EbookHeader(
                title = shelf.title,
                subtitle = if (path.isEmpty()) "اختر قسمًا ثم كتابًا" else path.last(),
                onBack = { if (path.isEmpty()) onBack() else path = path.dropLast(1) }
            )

            if (pills.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EbookPill(label = "الكل", active = path.isEmpty()) { path = emptyList() }
                    pills.forEach { name ->
                        EbookPill(label = name, active = path == listOf(name)) { path = listOf(name) }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    color = Ink.teal,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                )
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Ink.teal, strokeWidth = 2.dp)
                }
                return@Column
            }

            val rows = buildList {
                val tiles = folders.map { it.second } + books
                var i = 0
                while (i < tiles.size) {
                    add(tiles.subList(i, minOf(i + 3, tiles.size)))
                    i += 3
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(rows.size) { index ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows[index].forEach { item ->
                            when (item) {
                                is DirDto -> {
                                    val lib = folders.firstOrNull { it.second.path == item.path }?.first ?: shelf.refs.first().lib
                                    EbookFolderTile(
                                        name = item.name,
                                        works = item.works,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val rel = relativeDirName(item.path, fullPathFor(lib))
                                            if (rel.isNotBlank()) path = path + rel.split('/').filter { it.isNotBlank() }
                                        }
                                    )
                                }
                                is EbookRef -> EbookGridItem(
                                    ref = item,
                                    store = store,
                                    busy = busyPath == item.book.path,
                                    progress = if (busyPath == item.book.path) progress else 0f,
                                    modifier = Modifier.weight(1f),
                                    onOpen = { sheet = item },
                                    onDownload = { startDownload(item) }
                                )
                            }
                        }
                        repeat(3 - rows[index].size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = sheet != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xC0050709))
                    .clickable { sheet = null }
            )
        }
        AnimatedVisibility(
            visible = sheet != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            val ref = sheet
            if (ref != null) {
                EbookBookCard(
                    ref = ref,
                    store = store,
                    onClose = { sheet = null },
                    onAdd = { startDownload(ref) },
                    onPreview = { startPreview(ref) }
                )
            }
        }

        if (preview != null) {
            EbookPreview(
                ref = preview!!.first,
                text = preview!!.second,
                loading = previewLoading,
                onClose = { preview = null },
                onAdd = { preview?.let { startDownload(it.first) }; preview = null }
            )
        }
    }
}

@Composable
private fun EbookPill(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(
                if (active) Ink.teal.copy(alpha = 0.16f) else Color(0x0FFFFFFF),
                RoundedCornerShape(20.dp)
            )
            .border(
                1.dp,
                if (active) Ink.teal.copy(alpha = 0.42f) else Ink.glassBorder,
                RoundedCornerShape(20.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) Ink.mint else Ink.textSecondary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EbookFolderTile(name: String, works: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .height(176.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x08FFFFFF))),
                RoundedCornerShape(16.dp)
            )
            .border(1.dp, Ink.glassBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.Folder, null, tint = Ink.teal.copy(alpha = 0.75f), modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            color = Ink.textPrimary,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (works > 0) {
            Spacer(Modifier.height(6.dp))
            Text(works.groupedAr(), color = Ink.textFaint, fontSize = 9.sp)
        }
    }
}

@Composable
private fun EbookGridItem(
    ref: EbookRef,
    store: LibraryStore,
    busy: Boolean,
    progress: Float,
    modifier: Modifier,
    onOpen: () -> Unit,
    onDownload: () -> Unit
) {
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(162.dp)
                .background(Color(0x22000000), RoundedCornerShape(4.dp))
                .clickable { onOpen() }
        ) {
            OnlineCover(
                title = ref.book.title,
                author = onlineAuthor(ref.book),
                seed = seedFor(ref.book),
                coverUrl = coverUrlFor(ref.book),
                store = store,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(26.dp)
                    .background(Color(0xCC090D0F), RoundedCornerShape(13.dp))
                    .border(1.dp, Ink.teal.copy(alpha = 0.5f), RoundedCornerShape(13.dp))
                    .clickable(enabled = !busy) { onDownload() },
                contentAlignment = Alignment.Center
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        progress = { progress },
                        color = Ink.teal,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Icon(Icons.Rounded.CloudDownload, "تحميل", tint = Ink.teal, modifier = Modifier.size(15.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = ref.book.title,
            color = Ink.textPrimary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = listOf(onlineAuthor(ref.book), formatSize(ref.book.bytes))
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            color = Ink.textFaint,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The book card: what the record says, the source path as a small line, one clear action. */
@Composable
private fun EbookBookCard(
    ref: EbookRef,
    store: LibraryStore,
    onClose: () -> Unit,
    onAdd: () -> Unit,
    onPreview: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xF21E262A), Color(0xFF0F1417))),
                    RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
                )
                .border(1.dp, Ink.glassBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Box(
                Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .background(Color(0x38FFFFFF), RoundedCornerShape(2.dp))
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OnlineCover(
                    title = ref.book.title,
                    author = onlineAuthor(ref.book),
                    seed = seedFor(ref.book),
                    coverUrl = coverUrlFor(ref.book),
                    store = store,
                    modifier = Modifier
                        .width(92.dp)
                        .height(134.dp)
                        .background(Color(0x22000000), RoundedCornerShape(4.dp))
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = ref.book.title,
                        color = Ink.textPrimary,
                        fontFamily = bookFontFamily(),
                        fontSize = 19.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    val author = onlineAuthor(ref.book)
                    if (author.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(author, color = Ink.textSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EbookMetaChip(if (ref.lib == "ar") "المكتبة العربية" else "المكتبة الإنجليزية")
                        EbookMetaChip(formatSize(ref.book.bytes))
                        if (ref.book.license.isNotBlank()) {
                            EbookMetaChip(arabicLicence(ref.book))
                        }
                    }
                }
            }
            Spacer(Modifier.height(11.dp))
            Text(
                text = "المصدر · " + ref.lib + ".jic.io · " + ref.book.path.replace("/", " / "),
                color = Ink.textFaint,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .background(Brush.verticalGradient(listOf(Color(0xFF54D3B9), Color(0xFF3FB49E))), RoundedCornerShape(16.dp))
                        .clickable { onAdd() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("أضف إلى مكتبتي", color = Color(0xFF08201C), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(46.dp)
                        .background(Ink.glassFill, RoundedCornerShape(16.dp))
                        .border(1.dp, Ink.glassBorder, RoundedCornerShape(16.dp))
                        .clickable { onPreview() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("معاينة", color = Ink.textPrimary, fontSize = 12.5.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Text("إغلاق", color = Ink.textFaint, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun EbookMetaChip(text: String) {
    Box(
        Modifier
            .background(Ink.glassFill, RoundedCornerShape(14.dp))
            .border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(text, color = Ink.textSecondary, fontSize = 9.5.sp, maxLines = 1)
    }
}

/** A look inside before adding it: the catalogue's own text, nothing written to the library. */
@Composable
private fun EbookPreview(
    ref: EbookRef,
    text: String,
    loading: Boolean,
    onClose: () -> Unit,
    onAdd: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(Ink.bgMid)) {
        Column(Modifier.fillMaxSize()) {
            EbookHeader(title = ref.book.title, subtitle = "معاينة", onBack = onClose)
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Ink.teal, strokeWidth = 2.dp)
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = text.ifBlank { "تعذّرت قراءة نص هذا الكتاب الآن." },
                            color = Ink.textPrimary,
                            fontFamily = bookFontFamily(),
                            fontSize = 17.sp,
                            lineHeight = 30.sp
                        )
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .height(46.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFF54D3B9), Color(0xFF3FB49E))), RoundedCornerShape(16.dp))
                    .clickable { onAdd() },
                contentAlignment = Alignment.Center
            ) {
                Text("أضف إلى مكتبتي", color = Color(0xFF08201C), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
