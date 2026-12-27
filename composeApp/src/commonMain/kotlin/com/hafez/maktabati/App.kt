package com.hafez.maktabati

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface Dest {
    data object Library : Dest
    data object Shelves : Dest
    data object More : Dest
    data object OnlineShelves : Dest
    data class OnlineShelfDest(val shelfId: String) : Dest
    data class ShelfDetail(val shelfId: String) : Dest
    data class GroupList(val kind: String) : Dest
    data class BookInfo(val bookId: String) : Dest
    data class Reading(val bookId: String) : Dest
}

@Composable
fun App(platform: Platform, autoOpen: String? = null, holdSplash: Boolean = false) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaktabatiTheme {
            val store = remember { LibraryStore(platform).also { it.load() } }
            val data by store.state.collectAsState()
            val scope = rememberCoroutineScope()
            val importer = remember { ImportService(platform, store) }

            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                if (!holdSplash) {
                    delay(1500)
                    showSplash = false
                }
            }
            val splashAlpha by animateFloatAsState(
                targetValue = if (showSplash) 1f else 0f,
                animationSpec = tween(durationMillis = if (platform.reduceMotion) 0 else 480)
            )
            var stack by remember { mutableStateOf(listOf<Dest>(Dest.Library)) }
            var showSetup by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { if (!data.setupDone || autoOpen == "setup") showSetup = true }
            var importing by remember { mutableStateOf(false) }
            var banner by remember { mutableStateOf("") }

            fun push(dest: Dest) { stack = stack + dest }
            fun pop() { if (stack.size > 1) stack = stack.dropLast(1) }

            val launchPicker = platform.rememberPicker { files ->
                if (files.isNotEmpty()) {
                    scope.launch {
                        importing = true
                        val outcome = importer.importAll(files)
                        importing = false
                        banner = when {
                            outcome.added.isNotEmpty() && outcome.failed.isEmpty() ->
                                "تمت إضافة " + booksCountLabel(outcome.added.size) + " إلى مكتبتك"
                            outcome.added.isNotEmpty() ->
                                "أُضيف " + booksCountLabel(outcome.added.size) + " وتعذّر " + outcome.failed.size.ar()
                            else -> "تعذّر استيراد الملفات، تأكد أن الملف PDF أو EPUB"
                        }
                    }
                }
            }

            LaunchedEffect(autoOpen, data.books.size) {
                if (autoOpen != null && stack.size == 1) {
                    when {
                        autoOpen == "shelves" -> stack = listOf(Dest.Shelves)
                        autoOpen == "more" -> stack = listOf(Dest.More)
                        autoOpen == "online" -> stack = listOf(Dest.OnlineShelves)
                        autoOpen.startsWith("info:") -> data.books.getOrNull(autoOpen.removePrefix("info:").toIntOrNull() ?: -1)?.let { stack = stack + Dest.BookInfo(it.id) }
                        autoOpen.startsWith("book:") -> data.books.getOrNull(autoOpen.removePrefix("book:").toIntOrNull() ?: -1)?.let { stack = stack + Dest.Reading(it.id) }
                        autoOpen.startsWith("onlineshelf:") ->
                            stack = listOf(Dest.OnlineShelves, Dest.OnlineShelfDest(autoOpen.removePrefix("onlineshelf:")))
                        else -> data.books.firstOrNull { it.title.contains(autoOpen) || it.fileName.contains(autoOpen) }
                            ?.let { stack = stack + Dest.Reading(it.id) }
                    }
                }
            }

            LaunchedEffect(banner) {
                if (banner.isNotEmpty()) {
                    delay(4000)
                    banner = ""
                }
            }

            SystemBackHandler(enabled = stack.size > 1) { pop() }

            // A local book whose file carried no details gets one careful look on the internet,
            // a few books at a time, and never again once it has been looked at.
            LaunchedEffect(data.books.size) {
                while (true) {
                    val pending = store.state.value.books.count { it.source == null && it.metaCheckedAt == 0L && it.title.isNotBlank() }
                    if (pending == 0) break
                    MetadataMatch.enrichPending(platform, store, limit = 4)
                    val left = store.state.value.books.count { it.source == null && it.metaCheckedAt == 0L && it.title.isNotBlank() }
                    if (left >= pending) break
                    delay(250)
                }
            }

            val dest = stack.last()
            val showDock = dest is Dest.Library || dest is Dest.Shelves || dest is Dest.More

            AppBackground {
                // The whole app sits above the system navigation bar. Without this the dock and
                // the last rows of a scrolling screen are drawn under it on a phone.
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    when (dest) {
                        is Dest.Library -> LibraryScreen(
                            data = data,
                            store = store,
                            onOpenBook = { push(Dest.Reading(it.id)) },
                            onBookInfo = { push(Dest.BookInfo(it.id)) },
                            onImport = launchPicker,
                            onGroup = { kind -> push(Dest.GroupList(kind)) }
                        )
                        is Dest.Shelves -> ShelvesScreen(
                            data = data,
                            store = store,
                            onShelf = { push(Dest.ShelfDetail(it.id)) },
                            onCreateShelf = { name -> store.addShelf(name) },
                            onImport = launchPicker,
                            onOpenBook = { push(Dest.Reading(it.id)) }
                        )
                        is Dest.More -> MoreScreen(
                            data = data,
                            store = store,
                            platform = platform,
                            onImport = launchPicker,
                            onOnline = { push(Dest.OnlineShelves) }
                        )
                        is Dest.OnlineShelves -> EbookShelvesScreen(
                            platform = platform,
                            store = store,
                            onBack = { pop() },
                            onOpenShelf = { shelfId -> push(Dest.OnlineShelfDest(shelfId)) }
                        )
                        is Dest.OnlineShelfDest -> {
                            val shelf = OnlineShelves.all.firstOrNull { it.id == dest.shelfId }
                            if (shelf == null) {
                                LaunchedEffect(Unit) { pop() }
                            } else {
                                EbookHallScreen(
                                    shelf = shelf,
                                    platform = platform,
                                    store = store,
                                    importer = importer,
                                    onBack = { pop() },
                                    onDownloaded = { book -> banner = "أُضيف إلى مكتبتك: " + book.title }
                                )
                            }
                        }
                        is Dest.ShelfDetail -> {
                            // A built-in shelf (قيد القراءة, المفضلة, ...) has no membership of its
                            // own: its books are worked out from the books themselves. Only a shelf he
                            // made keeps a list of its books.
                            val shelf = data.shelves.firstOrNull { it.id == dest.shelfId }
                            val books = if (shelf != null) {
                                data.books.filter { it.shelfIds.contains(shelf.id) }
                            } else {
                                groupBooks(data.books, dest.shelfId)
                            }
                            ShelfScreen(
                                shelf = shelf,
                                title = shelf?.name ?: smartShelfName(dest.shelfId),
                                books = books,
                                allBooks = data.books,
                                store = store,
                                reduceMotion = platform.reduceMotion,
                                onOpen = { push(Dest.Reading(it.id)) },
                                onBack = { pop() }
                            )
                        }
                        is Dest.GroupList -> {
                            val books = groupBooks(data.books, dest.kind)
                            BookGridScreen(
                                title = groupTitle(dest.kind),
                                subtitle = booksCountLabel(books.size),
                                books = books,
                                store = store,
                                onOpen = { push(Dest.Reading(it.id)) },
                                onInfo = { push(Dest.BookInfo(it.id)) },
                                onBack = { pop() }
                            )
                        }
                        is Dest.BookInfo -> {
                            val book = data.books.firstOrNull { it.id == dest.bookId }
                            if (book == null) {
                                LaunchedEffect(Unit) { pop() }
                            } else {
                                BookScreen(
                                    book = book,
                                    data = data,
                                    store = store,
                                    onRead = { push(Dest.Reading(book.id)) },
                                    onBack = { pop() }
                                )
                            }
                        }
                        is Dest.Reading -> {
                            val book = data.books.firstOrNull { it.id == dest.bookId }
                            if (book == null) {
                                LaunchedEffect(Unit) { pop() }
                            } else {
                                ReaderScreen(
                                    book = book,
                                    store = store,
                                    platform = platform,
                                    onClose = {
                                        // pop() runs only after the close animation has landed,
                                        // so the settle that follows never overlaps it.
                                        pop()
                                        store.promoteToFront(book.id)
                                        store.refreshStages()
                                    }
                                )
                            }
                        }
                    }

                    if (showDock) {
                        val selected = when (dest) {
                            is Dest.Library -> 0
                            is Dest.Shelves -> 1
                            is Dest.More -> 3
                            else -> 0
                        }
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            FloatingDock(selected = selected) { index ->
                                when (index) {
                                    0 -> stack = listOf(Dest.Library)
                                    1 -> stack = listOf(Dest.Shelves)
                                    2 -> {
                                        val resume = data.books
                                            .filter { it.inProgress }
                                            .maxByOrNull { it.lastOpenedAt }
                                            ?: data.books.maxByOrNull { it.lastOpenedAt }
                                        if (resume != null) push(Dest.Reading(resume.id))
                                        else stack = listOf(Dest.Library)
                                    }
                                    else -> stack = listOf(Dest.More)
                                }
                            }
                        }
                    }

                    if (showSetup) {
                        SetupScreen(
                            reduceMotion = platform.reduceMotion,
                            onDone = { halls -> store.setSetup(true, halls); showSetup = false },
                            onSkip = { store.setSetup(true, data.preferredHalls); showSetup = false }
                        )
                    }

                    if (splashAlpha > 0.01f) {
                        Box(Modifier.fillMaxSize().alpha(splashAlpha)) {
                            SplashScreen(reduceMotion = platform.reduceMotion)
                        }
                    }

                    if (banner.isNotEmpty()) {
                        ToastBanner(text = banner, visible = true, modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
                    }

                    if (importing) {
                        Box(
                            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassPanel(modifier = Modifier.padding(40.dp)) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(color = Ink.teal, strokeWidth = 2.dp)
                                    Spacer(Modifier.height(16.dp))
                                    Text("جارٍ الاستيراد…", color = Ink.textPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun groupBooks(books: List<Book>, kind: String): List<Book> = when (kind) {
    "progress" -> books.filter { it.inProgress }.sortedByDescending { it.lastOpenedAt }
    "unread" -> books.filter { !it.started }.sortedByDescending { it.addedAt }
    "finished" -> books.filter { it.finished }.sortedByDescending { it.lastOpenedAt }
    "favorite" -> books.filter { it.favorite }
    "audio" -> books.filter { it.format == BookFormat.AUDIO }.sortedByDescending { it.addedAt }
    else -> books.sortedByDescending { it.addedAt }
}

fun groupTitle(kind: String): String = when (kind) {
    "progress" -> "قيد القراءة"
    "unread" -> "لم تبدأ"
    "finished" -> "انتهيت منها"
    "favorite" -> "المفضلة"
    else -> "كل الكتب"
}
