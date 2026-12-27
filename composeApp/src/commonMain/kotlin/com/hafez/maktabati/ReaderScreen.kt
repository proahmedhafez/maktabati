package com.hafez.maktabati

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

private val invertFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
fun ReaderScreen(book: Book, store: LibraryStore, platform: Platform, onClose: () -> Unit) {
    LaunchedEffect(book.id) { store.markOpened(book.id) }

    val reduceMotion = platform.reduceMotion
    var from by remember { mutableStateOf(CoverRectHolder.rect) }
    val scope = rememberCoroutineScope()
    var rootRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var closing by remember { mutableStateOf(false) }
    val enter = remember { Animatable(if (from == null || reduceMotion) 1f else 0f) }
    // Hold the cover art over the reader surface until the first page is decoded.
    val coverArt = rememberCoverBitmap(store, book)
    var firstPageReady by remember(book.id) { mutableStateOf(book.format != BookFormat.PDF) }
    val coverHold by animateFloatAsState(
        targetValue = if (firstPageReady) 0f else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240)
    )

    LaunchedEffect(Unit) {
        if (enter.value < 1f) {
            enter.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
    }

    val closeWithMotion: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                CoverRectHolder.rects[book.id]?.let { from = it }
                if (!reduceMotion && from != null) {
                    enter.animateTo(0f, tween(durationMillis = 260, easing = FastOutLinearInEasing))
                }
                CoverRectHolder.rect = null
                onClose()
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootRect = it.boundsInWindow() }
            .graphicsLayer {
                val target = rootRect
                val src = from
                if (target != null && src != null && target.width > 0f && target.height > 0f) {
                    val sx0 = (src.width / target.width).coerceIn(0.18f, 1f)
                    val sy0 = (src.height / target.height).coerceIn(0.18f, 1f)
                    scaleX = sx0 + (1f - sx0) * enter.value
                    scaleY = sy0 + (1f - sy0) * enter.value
                    translationX = (src.center.x - target.center.x) * (1f - enter.value)
                    translationY = (src.center.y - target.center.y) * (1f - enter.value)
                    alpha = 0.92f + 0.08f * enter.value
                }
            }
    ) {
        when (book.format) {
            BookFormat.AUDIO -> AudioPlayerScreen(book = book, store = store, platform = platform, onClose = closeWithMotion)
            BookFormat.PDF -> PdfReader(book = book, store = store, platform = platform, onClose = closeWithMotion, onFirstPage = { firstPageReady = true })
            else -> TextReader(book = book, store = store, platform = platform, onClose = closeWithMotion, onFirstPage = { firstPageReady = true })
        }

        if (coverHold > 0.01f) {
            Box(
                Modifier.fillMaxSize().background(Ink.bgMid).graphicsLayer { alpha = coverHold },
                contentAlignment = Alignment.Center
            ) {
                BookCoverView(book = book, cover = coverArt, width = 190.dp, showProgress = false)
            }
        }
    }
}

@Composable
fun ReaderFrame(
    palette: ReaderPalette,
    title: String,
    subtitle: String,
    progress: Float,
    startLabel: String,
    endLabel: String,
    bookmarked: Boolean,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onBack: () -> Unit,
    onBookmark: () -> Unit,
    onToc: () -> Unit,
    onFont: () -> Unit,
    onTheme: () -> Unit,
    onSeek: (Float) -> Unit,
    invertAvailable: Boolean = false,
    inverted: Boolean = false,
    onInvert: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Box(Modifier.fillMaxSize(), content = content)

        if (chromeVisible) {
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(19.dp))
                            .background(palette.chrome)
                            .border(1.dp, Ink.glassBorder, RoundedCornerShape(19.dp))
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.ArrowForward, "رجوع", tint = palette.text, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            title, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(subtitle, color = palette.muted, fontSize = 10.sp, maxLines = 1)
                    }
                    Spacer(Modifier.width(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(19.dp))
                                .background(palette.chrome)
                                .border(1.dp, Ink.glassBorder, RoundedCornerShape(19.dp))
                                .clickable { onBookmark() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                "إشارة",
                                tint = if (bookmarked) palette.accent else palette.text,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(19.dp))
                                .background(palette.chrome)
                                .border(1.dp, Ink.glassBorder, RoundedCornerShape(19.dp))
                                .clickable { onToc() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.FormatListBulleted, "فهرس", tint = palette.text, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(startLabel, color = palette.muted, fontSize = 10.sp)
                    Spacer(Modifier.weight(1f))
                    Text(endLabel, color = palette.muted, fontSize = 10.sp)
                }
                var dragFraction by remember { mutableStateOf<Float?>(null) }
                SeekBar(
                    progress = progress,
                    onSeek = onSeek,
                    accent = palette.accent,
                    track = palette.muted.copy(alpha = 0.25f),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(24.dp))
                        .background(palette.chrome)
                        .border(1.dp, Ink.glassBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReaderControl(Icons.Rounded.FormatListBulleted, "فهرس", palette, onToc)
                    ReaderControl(Icons.Rounded.TextFields, "حجم الخط", palette, onFont)
                    if (invertAvailable) {
                        ReaderControl(
                            Icons.Rounded.Contrast,
                            if (inverted) "الألوان معكوسة" else "عكس الألوان",
                            palette,
                            onInvert
                        )
                    }
                    ReaderControl(Icons.Rounded.DarkMode, "المظهر", palette, onTheme)
                    ReaderControl(if (bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "إشارة", palette, onBookmark)
                }
            }
        }
    }
}

@Composable
fun ReaderControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: ReaderPalette,
    onClick: () -> Unit
) {
    Box(
        Modifier.width(58.dp).height(36.dp).clip(RoundedCornerShape(18.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = palette.text.copy(alpha = 0.85f), modifier = Modifier.size(19.dp))
    }
}

/* ------------------------------- PDF ------------------------------- */

@Composable
fun PdfReader(book: Book, store: LibraryStore, platform: Platform, onClose: () -> Unit, onFirstPage: () -> Unit = {}) {
    var paletteIndex by remember { mutableStateOf(0) }
    val palette = readerPalettes[paletteIndex]
    val docState = produceState<PdfDoc?>(null, book.id) {
        value = withContext(Dispatchers.Default) {
            platform.pdfEngine().open(store.bookFile(book).toString())
        }
    }
    val doc = docState.value
    var chromeVisible by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf(0) }
    var fontSize by remember { mutableStateOf(20f) }
    var pageTone by remember { mutableStateOf(2) }
    val scope = rememberCoroutineScope()

    if (doc == null) {
        Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Ink.teal, strokeWidth = 2.dp)
        }
        return
    }

    DisposableEffect(doc) { onDispose { doc.close() } }

    val scanned = produceState(false, book.id) {
        value = withContext(Dispatchers.Default) {
            try { doc.pageText(0).isBlank() } catch (t: Throwable) { false }
        }
    }
    val inverted = book.invertPages
    val pages = maxOf(doc.pageCount, 1)
    val pagerState = rememberPagerState(initialPage = book.position.page.coerceIn(0, pages - 1)) { pages }
    val tocState = produceState<List<TocEntry>>(emptyList(), book.id) {
        value = withContext(Dispatchers.Default) { doc.outline() }
    }
    val toc = tocState.value
    val bookmarks = store.bookmarksFor(book.id)
    val currentPage = pagerState.currentPage
    val bookmarked = bookmarks.any { it.page == currentPage }

        // Only a page the reader actually turned may be written. The first composition already
    // sits on the restored page, so it is not a turn and must not touch the saved position.
    var lastWrittenPage by remember(book.id) { mutableStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState.currentPage) {
        val page = pagerState.currentPage
        if (page == lastWrittenPage) return@LaunchedEffect
        delay(500)
        if (page != pagerState.currentPage) return@LaunchedEffect
        lastWrittenPage = page
        store.updateBook(book.id) {
            it.copy(
                position = it.position.copy(page = page, updatedAt = currentTimeMillis()),
                lastOpenedAt = currentTimeMillis()
            )
        }
    }

    ReaderFrame(
        palette = palette,
        title = book.title,
        subtitle = "صفحة " + (currentPage + 1).ar() + " من " + pages.ar(),
        progress = (currentPage + 1).toFloat() / pages.toFloat(),
        startLabel = "صفحة " + (currentPage + 1).ar(),
        endLabel = percentText(((currentPage + 1) * 100) / pages),
        bookmarked = bookmarked,
        chromeVisible = chromeVisible,
        onToggleChrome = { chromeVisible = !chromeVisible },
        onBack = onClose,
        onBookmark = {
            store.toggleBookmark(book, currentPage, 0, 0f, "صفحة " + (currentPage + 1).ar())
        },
        onToc = { sheet = 1 },
        onFont = { sheet = 2 },
        onTheme = { sheet = 3 },
        invertAvailable = scanned.value,
        inverted = inverted,
        onInvert = { store.updateBook(book.id) { it.copy(invertPages = !it.invertPages) } },
        onSeek = { fraction ->
            val target = (fraction * (pages - 1)).toInt().coerceIn(0, pages - 1)
            scope.launch { pagerState.animateScrollToPage(target) }
        }
    ) {
        Box(
            // A tap detector, not a clickable: a clickable draws a press ripple on touch-down, so a
            // swipe would flash the controls before the page turned. This only reacts to a real tap.
            Modifier.fillMaxSize().padding(top = 70.dp, bottom = 96.dp)
                .pointerInput(Unit) { detectTapGestures { chromeVisible = !chromeVisible } }
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { index ->
                ZoomablePage(doc = doc, index = index, tone = pageTone, invert = inverted, onRendered = onFirstPage)
            }
        }
    }

    ReaderSheets(
        book = book,
        store = store,
        platform = platform,
        sheet = sheet,
        onSheet = { sheet = it },
        palette = palette,
        fontSize = fontSize,
        onFontSize = { fontSize = it },
        toc = toc,
        onJumpToPage = { page -> scope.launch { pagerState.animateScrollToPage(page.coerceIn(0, pages - 1)) } },
        onJumpToChapter = { chapter -> scope.launch { pagerState.animateScrollToPage(chapter.coerceIn(0, pages - 1)) } },
        currentPage = currentPage,
        chapterIndex = 0,
        chapterFraction = 0f,
        chapterTitle = null,
        paletteIndex = paletteIndex,
        onPalette = { paletteIndex = it },
        textProvider = { doc.pageText(currentPage) },
        pageTone = pageTone,
        onPageTone = { pageTone = it }
    )
}

@Composable
fun ZoomablePage(doc: PdfDoc, index: Int, tone: Int = 0, invert: Boolean = false, onRendered: () -> Unit = {}) {
    var bitmap by remember(index) { mutableStateOf<ImageBitmap?>(null) }
    var scale by remember(index) { mutableStateOf(1f) }
    var offset by remember(index) { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth
        LaunchedEffect(index, widthPx) {
            bitmap = withContext(Dispatchers.Default) { doc.renderPage(index, widthPx) }
            if (bitmap != null) onRendered()
        }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(index) {
                    // A one-finger drag at normal size belongs to the pager, not to this page:
                    // if this consumed it, the swipe could never turn the page. Zoom and pan are
                    // taken only from a pinch, or once the page is actually zoomed in.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zoomed = scale > 1.001f
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val next = (scale * zoom).coerceIn(1f, 4f)
                                scale = next
                                zoomed = next > 1.001f
                                offset = if (zoomed) offset + pan else Offset.Zero
                                event.changes.forEach { it.consume() }
                            } else if (zoomed) {
                                offset += event.calculatePan()
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val page = bitmap
            if (page == null) {
                CircularProgressIndicator(color = Ink.teal, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                ) {
                    Image(
                        bitmap = page,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = if (invert) invertFilter else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!invert) when (tone) {
                        1 -> Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.30f)))
                        2 -> Box(Modifier.matchParentSize().background(Color(0xFFEBD8B4).copy(alpha = 0.22f)))
                    }
                }
            }
        }
    }
}

/* ------------------------------- EPUB / TXT ------------------------------- */

@Composable
fun TextReader(book: Book, store: LibraryStore, platform: Platform, onClose: () -> Unit, onFirstPage: () -> Unit = {}) {
    var paletteIndex by remember { mutableStateOf(0) }
    val palette = readerPalettes[paletteIndex]
    var chromeVisible by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf(0) }
    var fontSize by remember { mutableStateOf(21f) }
    val scope = rememberCoroutineScope()

    val epubState = produceState<EpubBook?>(null, book.id) {
        value = withContext(Dispatchers.Default) {
            try {
                val bytes = FileSystem.SYSTEM.read(store.bookFile(book)) { readByteArray() }
                EpubParser.parse(bytes) ?: TxtParser.parse(bytes)
            } catch (t: Throwable) {
                t.rethrowIfCancelled()
                null
            }
        }
    }
    val epub = epubState.value
    LaunchedEffect(epub != null) { if (epub != null) onFirstPage() }

    if (epub == null) {
        Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Ink.teal, strokeWidth = 2.dp)
        }
        return
    }

    var chapterIndex by remember(book.id) { mutableStateOf(book.position.chapterIndex.coerceIn(0, epub.chapters.size - 1)) }
    val listState = rememberLazyListState()
    val chapter = epub.chapters[chapterIndex]
    val bookmarks = store.bookmarksFor(book.id)
    val bookmarked = bookmarks.any { it.chapterIndex == chapterIndex }

    // A chapter change is a real move, whether it came from the index or the slider, so it is
    // saved here instead of relying on the scroll collector, which cannot tell two chapters
    // with the same number of blocks apart. The first composition is the chapter he left the
    // book in, so it writes nothing.
    LaunchedEffect(chapterIndex) {
        listState.scrollToItem(0)
        if (chapterIndex != book.position.chapterIndex) {
            store.updateBook(book.id) {
                it.copy(
                    position = it.position.copy(
                        chapterIndex = chapterIndex,
                        chapterFraction = 0f,
                        updatedAt = currentTimeMillis()
                    )
                )
            }
        }
    }

    var scrollEmissions by remember(book.id) { mutableStateOf(0) }
    LaunchedEffect(listState, chapterIndex, epub.chapters.size) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.layoutInfo.totalItemsCount }
            .collect { (first, total) ->
                scrollEmissions++
                // The first value is the list before he has scrolled: on the chapter he left the
                // book in, it is not his reading position, so writing it would erase where he was.
                if (total == 0 || (scrollEmissions == 1 && chapterIndex == book.position.chapterIndex)) return@collect
                val fraction = if (total <= 1) 0f else (first.toFloat() / (total - 1).toFloat()).coerceIn(0f, 1f)
                delay(700)
                store.updateBook(book.id) {
                    it.copy(
                        position = it.position.copy(
                            chapterIndex = chapterIndex,
                            chapterFraction = fraction,
                            updatedAt = currentTimeMillis()
                        ),
                        lastOpenedAt = currentTimeMillis()
                    )
                }
            }
    }

    val overall = (chapterIndex + 0f) / epub.chapters.size.toFloat()

    ReaderFrame(
        palette = palette,
        title = book.title,
        subtitle = chapter.title.ifBlank { "الفصل " + (chapterIndex + 1).ar() },
        progress = overall.coerceIn(0f, 1f),
        startLabel = "الفصل " + (chapterIndex + 1).ar(),
        endLabel = percentText((overall * 100).toInt()),
        bookmarked = bookmarked,
        chromeVisible = chromeVisible,
        onToggleChrome = { chromeVisible = !chromeVisible },
        onBack = onClose,
        onBookmark = {
            store.toggleBookmark(book, 0, chapterIndex, 0f, chapter.title.ifBlank { "الفصل " + (chapterIndex + 1).ar() })
        },
        onToc = { sheet = 1 },
        onFont = { sheet = 2 },
        onTheme = { sheet = 3 },
        onSeek = { fraction ->
            val target = (fraction * (epub.chapters.size - 1)).toInt().coerceIn(0, epub.chapters.size - 1)
            chapterIndex = target
        }
    ) {
        Box(
            Modifier.fillMaxSize().padding(top = 72.dp, bottom = 100.dp)
        ) {
            Column(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { chromeVisible = !chromeVisible } }
            ) {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (chapter.title.isNotBlank()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.weight(1f).height(1.dp)
                                            .background(palette.muted.copy(alpha = 0.22f))
                                    )
                                    Text(
                                        chapter.title,
                                        color = palette.accent.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        fontFamily = bookFontFamily(),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                    Box(
                                        Modifier.weight(1f).height(1.dp)
                                            .background(palette.muted.copy(alpha = 0.22f))
                                    )
                                }
                            }
                        }
                        items(chapter.blocks.size) { index ->
                            BlockView(chapter.blocks[index], fontSize, palette)
                        }
                        item { Spacer(Modifier.height(40.dp)) }
                    }
                }
            }
        }
    }

    ReaderSheets(
        book = book,
        store = store,
        platform = platform,
        sheet = sheet,
        onSheet = { sheet = it },
        palette = palette,
        fontSize = fontSize,
        onFontSize = { fontSize = it },
        toc = epub.toc,
        onJumpToPage = { },
        onJumpToChapter = { index -> chapterIndex = index.coerceIn(0, epub.chapters.size - 1) },
        currentPage = 0,
        chapterIndex = chapterIndex,
        chapterFraction = 0f,
        chapterTitle = chapter.title,
        paletteIndex = paletteIndex,
        onPalette = { paletteIndex = it },
        textProvider = {
            chapter.blocks.joinToString(" ") { block ->
                when (block) {
                    is EpubBlock.Heading -> block.text.text
                    is EpubBlock.Paragraph -> block.text.text
                    is EpubBlock.Quote -> block.text.text
                    is EpubBlock.Bullet -> block.text.text
                    else -> ""
                }
            }
        },
        onPageTone = { }
    )
}

@Composable
fun BlockView(block: EpubBlock, fontSize: Float, palette: ReaderPalette) {
    when (block) {
        is EpubBlock.Heading -> {
            Spacer(Modifier.height(12.dp))
            Text(
                text = block.text,
                color = palette.text,
                fontFamily = bookFontFamily(),
                fontSize = (fontSize + (7 - block.level) * 1.6f).sp,
                lineHeight = (fontSize * 1.7f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
        is EpubBlock.Paragraph -> {
            Text(
                text = block.text,
                color = palette.text,
                fontFamily = bookFontFamily(),
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 2.05f).sp,
                textAlign = TextAlign.Justify,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height((fontSize * 0.5f).dp))
        }
        is EpubBlock.Quote -> {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Box(Modifier.width(2.dp).height(28.dp).background(palette.accent.copy(alpha = 0.5f)))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = block.text,
                    color = palette.muted,
                    fontFamily = bookFontFamily(),
                    fontSize = (fontSize - 1).sp,
                    lineHeight = (fontSize * 1.9f).sp,
                    textAlign = TextAlign.Justify
                )
            }
        }
        is EpubBlock.Bullet -> {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(block.marker, color = palette.accent, fontSize = fontSize.sp, fontFamily = bookFontFamily())
                Spacer(Modifier.width(8.dp))
                Text(
                    text = block.text,
                    color = palette.text,
                    fontFamily = bookFontFamily(),
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.95f).sp,
                    textAlign = TextAlign.Justify
                )
            }
        }
        is EpubBlock.Rule -> {
            Box(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(1.dp).background(palette.muted.copy(alpha = 0.25f)))
        }
    }
}

/* ------------------------------- sheets ------------------------------- */

@Composable
fun ReaderSheets(
    book: Book,
    store: LibraryStore,
    platform: Platform,
    sheet: Int,
    onSheet: (Int) -> Unit,
    palette: ReaderPalette,
    fontSize: Float,
    onFontSize: (Float) -> Unit,
    toc: List<TocEntry>,
    onJumpToPage: (Int) -> Unit,
    onJumpToChapter: (Int) -> Unit,
    currentPage: Int,
    chapterIndex: Int,
    chapterFraction: Float,
    chapterTitle: String?,
    paletteIndex: Int,
    onPalette: (Int) -> Unit,
    pageTone: Int = 0,
    onPageTone: (Int) -> Unit = {},
    textProvider: () -> String
) {
    var ttsMessage by remember { mutableStateOf("") }
    val tts = platform.ttsEngine()

    SheetHost(visible = sheet == 1, onDismiss = { onSheet(0) }) {
        SheetTitle("الفهرس")
        Spacer(Modifier.height(12.dp))
        if (toc.isEmpty()) {
            Text(
                "لا يوجد فهرس داخل هذا الملف. يمكنك التنقل بالصفحات أو الإشارات.",
                color = Ink.textSecondary,
                fontSize = 12.sp
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                items(toc.size) { index ->
                    val entry = toc[index]
                    val active = if (book.format == BookFormat.EPUB) entry.page == chapterIndex else false
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (book.format == BookFormat.EPUB) onJumpToChapter(entry.page) else onJumpToPage(entry.page)
                                onSheet(0)
                            }
                            .padding(start = (entry.level * 14).dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            entry.title,
                            color = if (active) Ink.mint else Ink.textPrimary,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (book.format == BookFormat.EPUB) "فصل " + (entry.page + 1).ar() else "صفحة " + (entry.page + 1).ar(),
                            color = Ink.textFaint,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val marks = store.bookmarksFor(book.id)
        if (marks.isNotEmpty()) {
            Text("الإشارات", color = Ink.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            marks.forEach { mark ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Bookmark, null, tint = Ink.teal, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        mark.label,
                        color = Ink.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f).clickable {
                            if (book.format == BookFormat.EPUB) onJumpToChapter(mark.chapterIndex) else onJumpToPage(mark.page)
                            onSheet(0)
                        }
                    )
                    Text(
                        "حذف",
                        color = Ink.danger.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { store.deleteBookmark(mark.id) }
                    )
                }
            }
        }
    }

    SheetHost(visible = sheet == 2, onDismiss = { onSheet(0) }) {
        SheetTitle("حجم الخط")
        Spacer(Modifier.height(6.dp))
        Text(
            if (book.format == BookFormat.PDF) "تكبير الصفحة بالإصبعين شغّال داخل الصفحة." else "حجم نص الكتاب.",
            color = Ink.textSecondary,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))
        Slider(
            value = fontSize,
            onValueChange = onFontSize,
            valueRange = 15f..30f,
            colors = SliderDefaults.colors(thumbColor = Ink.teal, activeTrackColor = Ink.teal)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(fontSize.toInt().ar(), color = Ink.mint, fontSize = 13.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text("القراءة الصوتية", color = Ink.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(
            if (tts == null) "القراءة الصوتية مش متاحة على الجهاز ده."
            else "بصوت الجهاز (" + tts.selectedVoiceName() + "). وإذا كان الملف بلا نص مقروء فسيُنبّهك.",
            color = Ink.textSecondary,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.teal.copy(alpha = 0.16f))
                    .border(1.dp, Ink.teal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable {
                        val engine = tts
                        if (engine == null) {
                            ttsMessage = "القراءة الصوتية مش متاحة على الجهاز ده."
                        } else {
                            val text = textProvider()
                            if (text.isBlank()) {
                                ttsMessage = "الموضع الحالي بلا نص مقروء. وإذا كان الملف صورًا ممسوحة ضوئيًا فلا يوجد نص للقراءة."
                            } else {
                                val started = engine.speak(text, 1f)
                                ttsMessage = if (started) "" else "تعذّر تشغيل الصوت، جرّب صوتًا آخر من الإعدادات."
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Ink.mint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("استمع من هنا", color = Ink.mint, fontSize = 12.sp)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.glassFill)
                    .border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
                    .clickable { tts?.stop() }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Stop, null, tint = Ink.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("إيقاف", color = Ink.textSecondary, fontSize = 12.sp)
            }
        }
        if (ttsMessage.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(ttsMessage, color = Ink.danger, fontSize = 11.sp)
        }
    }

    SheetHost(visible = sheet == 3, onDismiss = { onSheet(0) }) {
        SheetTitle("المظهر")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            readerPalettes.forEachIndexed { index, item ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(item.background)
                        .border(
                            1.dp,
                            if (index == paletteIndex) Ink.teal else Ink.glassBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onPalette(index) }
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(item.name, color = item.text, fontSize = 12.sp)
                }
            }
        }
        if (book.format == BookFormat.PDF) {
            Spacer(Modifier.height(18.dp))
            Text("ورقة الصفحة", color = Ink.textPrimary, fontSize = 12.5.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "تبقى الصفحة الممسوحة بيضاء كما هي، ونضبط إضاءتها فقط.",
                color = Ink.textFaint,
                fontSize = 10.5.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("عادي", "مخفّف", "ورقي دافئ").forEachIndexed { index, label ->
                    val active = index == pageTone
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Ink.teal.copy(alpha = 0.16f) else Ink.glassFill)
                            .border(
                                1.dp,
                                if (active) Ink.teal.copy(alpha = 0.5f) else Ink.glassBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onPageTone(index) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (active) Ink.mint else Ink.textSecondary, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}
