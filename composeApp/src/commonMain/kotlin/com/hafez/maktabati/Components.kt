package com.hafez.maktabati

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Ink.bgTop, Ink.bgMid, Ink.bgBottom)))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.04f)
            val radius = size.width * 0.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Ink.teal.copy(alpha = 0.15f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }
        content()
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    fill: Color = Ink.glassFill,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, Brush.verticalGradient(listOf(Ink.glassBorder, Color(0x0DFFFFFF))), shape),
        content = content
    )
}

@Composable
fun CircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Ink.textPrimary
) {
    // A press is felt, not just fired: the button dips and its glass brightens while held.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dip by animateFloatAsState(if (pressed) 0.9f else 1f, tween(durationMillis = 110))
    val glass by animateFloatAsState(if (pressed) 1f else 0f, tween(durationMillis = 110))
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = dip; scaleY = dip }
            .size(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Ink.glassFill)
            .background(Ink.teal.copy(alpha = 0.18f * glass))
            .border(1.dp, Ink.glassBorder, RoundedCornerShape(20.dp))
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
fun FilterChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            // Selecting a filter eases in instead of flipping: fill, outline and label colour
            // travel together over 180 ms, and the chip dips slightly under the finger.
            val fill by androidx.compose.animation.animateColorAsState(
                targetValue = if (active) Ink.teal.copy(alpha = 0.16f) else Ink.glassFill,
                animationSpec = tween(durationMillis = 180)
            )
            val line by androidx.compose.animation.animateColorAsState(
                targetValue = if (active) Ink.teal.copy(alpha = 0.55f) else Ink.glassBorder,
                animationSpec = tween(durationMillis = 180)
            )
            val ink by androidx.compose.animation.animateColorAsState(
                targetValue = if (active) Ink.mint else Ink.textSecondary,
                animationSpec = tween(durationMillis = 180)
            )
            val chipInteraction = remember { MutableInteractionSource() }
            val chipPressed by chipInteraction.collectIsPressedAsState()
            val chipPress by animateFloatAsState(
                targetValue = if (chipPressed) 0.94f else 1f,
                animationSpec = tween(durationMillis = 110)
            )
            Box(
                modifier = Modifier
                    .graphicsLayer { scaleX = chipPress; scaleY = chipPress }
                    .clip(RoundedCornerShape(18.dp))
                    .background(fill)
                    .border(1.dp, line, RoundedCornerShape(18.dp))
                    .clickable(interactionSource = chipInteraction, indication = null) { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = ink,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun rememberCoverBitmap(store: LibraryStore, book: Book): ImageBitmap? {
    val coverName = book.coverFile ?: return null
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = book.id, key2 = coverName) {
        value = withContext(Dispatchers.Default) {
            try {
                val path = store.coversDir / coverName
                if (!FileSystem.SYSTEM.exists(path)) null
                else decodeImage(FileSystem.SYSTEM.read(path) { readByteArray() })
            } catch (t: Throwable) {
                null
            }
        }
    }
    return state
}

/**
 * The app's own jacket, used whenever a book has no cover of its own. Seeded from the
 * book so it never changes between openings: same ground, same motif, same rule.
 * Title and author are set in the book face, the way a printed jacket carries them.
 */
@Composable
fun GeneratedJacket(title: String, author: String, seed: Int, modifier: Modifier = Modifier) {
    val palette = coverPalette[seed.mod(coverPalette.size)]
    val base = palette.first
    val accent = palette.second
    BoxWithConstraints(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    base.copy(alpha = 1f),
                    base.copy(alpha = 1f).copy(red = base.red * 0.55f, green = base.green * 0.55f, blue = base.blue * 0.6f)
                )
            )
        )
    ) {
        Canvas(Modifier.fillMaxSize()) { drawCoverMotif(seed, accent) }
        val w = maxWidth.value
        val titleSize = (w * 0.142f).coerceIn(6.5f, 13.5f)
        val authorSize = (w * 0.098f).coerceIn(5f, 9.5f)
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = (w * 0.13f).dp, vertical = (w * 0.15f).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = Color(0xFFF7F1E4),
                fontFamily = bookFontFamily(),
                fontSize = titleSize.sp,
                lineHeight = (titleSize * 1.34f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
            if (author.isNotBlank()) {
                Spacer(Modifier.height((w * 0.055f).dp))
                Text(
                    text = author,
                    color = accent.copy(alpha = 0.9f),
                    fontSize = authorSize.sp,
                    lineHeight = (authorSize * 1.35f).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // The hairline frame a printed jacket carries.
        Box(
            Modifier.fillMaxSize().padding(4.dp)
                .border(1.dp, accent.copy(alpha = 0.26f), RoundedCornerShape(2.dp))
        )
    }
}

@Composable
fun GeneratedCoverArt(book: Book, modifier: Modifier = Modifier) =
    GeneratedJacket(book.title, book.author, book.colorSeed, modifier)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCoverMotif(seed: Int, accent: Color) {
    val w = size.width
    val h = size.height
    when (seed.mod(6)) {
        0 -> {
            // dome on a horizon
            val r = w * 0.30f
            drawCircle(
                color = accent.copy(alpha = 0.30f),
                radius = r,
                center = Offset(w * 0.5f, h * 0.30f)
            )
            drawLine(
                color = accent.copy(alpha = 0.34f),
                start = Offset(w * 0.18f, h * 0.30f),
                end = Offset(w * 0.82f, h * 0.30f),
                strokeWidth = 1.dp.toPx()
            )
        }
        1 -> {
            // ring with a dot
            drawCircle(
                color = accent.copy(alpha = 0.38f),
                radius = w * 0.17f,
                center = Offset(w * 0.5f, h * 0.24f),
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = w * 0.035f,
                center = Offset(w * 0.5f, h * 0.24f)
            )
        }
        2 -> {
            // rays
            val cx = w * 0.5f
            val cy = h * 0.22f
            for (i in 0 until 12) {
                val angle = (i * 30.0) * 3.14159 / 180.0
                val inner = w * 0.10f
                val outer = w * 0.30f
                drawLine(
                    color = accent.copy(alpha = 0.26f),
                    start = Offset(cx + (kotlin.math.cos(angle) * inner).toFloat(), cy + (kotlin.math.sin(angle) * inner).toFloat()),
                    end = Offset(cx + (kotlin.math.cos(angle) * outer).toFloat(), cy + (kotlin.math.sin(angle) * outer).toFloat()),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        3 -> {
            // chevrons
            for (i in 0 until 5) {
                val y = h * (0.12f + i * 0.055f)
                val p = androidx.compose.ui.graphics.Path()
                p.moveTo(w * 0.16f, y)
                p.lineTo(w * 0.5f, y + h * 0.045f)
                p.lineTo(w * 0.84f, y)
                drawPath(p, color = accent.copy(alpha = 0.26f), style = Stroke(width = 1.3.dp.toPx()))
            }
        }
        4 -> {
            // plaid
            for (i in 0 until 4) {
                val x = w * (0.18f + i * 0.22f)
                drawLine(accent.copy(alpha = 0.20f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
            }
            for (i in 0 until 6) {
                val y = h * (0.12f + i * 0.15f)
                drawLine(accent.copy(alpha = 0.20f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
        }
        else -> {
            // waves
            for (i in 0 until 3) {
                val y = h * (0.16f + i * 0.05f)
                val path = androidx.compose.ui.graphics.Path()
                path.moveTo(0f, y)
                path.cubicTo(w * 0.25f, y - h * 0.03f, w * 0.55f, y + h * 0.03f, w, y)
                drawPath(path, color = accent.copy(alpha = 0.30f), style = Stroke(width = 1.2.dp.toPx()))
            }
        }
    }
}

@Composable
fun BookCoverView(
    book: Book,
    cover: ImageBitmap?,
    width: Dp,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true
) {
    val height = width * 1.5f
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(12.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.6f), spotColor = Color.Black.copy(alpha = 0.6f))
            .clip(shape)
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = book.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            GeneratedCoverArt(book, Modifier.fillMaxSize())
        }
        // spine light on the right edge (RTL start)
        Box(
            Modifier.align(Alignment.CenterStart).fillMaxHeight().width(3.dp)
                .background(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, Color.Black.copy(alpha = 0.22f))
                )
            )
        )
        Box(
            Modifier.align(Alignment.BottomEnd).padding(5.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.Black.copy(alpha = 0.32f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = if (book.format == BookFormat.PDF) "PDF" else if (book.format == BookFormat.EPUB) "EPUB" else "TXT",
                color = Color(0xCCFFFFFF),
                fontSize = 7.sp
            )
        }
        if (showProgress && book.progress > 0f) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.35f))) {
                Box(
                    Modifier.align(Alignment.CenterStart).fillMaxWidth(book.progress).fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(Ink.teal, Ink.mint)))
                )
            }
        }
    }
}

@Composable
fun ShelfRow(
    books: List<Book>,
    store: LibraryStore,
    onOpen: (Book) -> Unit,
    coverWidth: Dp = 104.dp
) {
    val coverHeight = coverWidth * 1.5f
    // A shelf scrolls: the next card peeks at the edge so the row reads as continuing,
    // and no book can fall off the end of a capped row and become unreachable.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val rowDensity = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(books.map { it.id }) {
            }
    androidx.compose.foundation.lazy.LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 44.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(books, key = { it.id }) { book ->
            val cover = rememberCoverBitmap(store, book)
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val press by animateFloatAsState(
                targetValue = if (pressed) 0.955f else 1f,
                animationSpec = tween(durationMillis = 120)
            )
            // Cards settle in when a row's contents change (a book moving between rows, an import),
            // instead of snapping into place.
            val isNew = remember(book.id) { SettleTracker.isNew(book.id) }
            val appear = remember(book.id) { androidx.compose.animation.core.Animatable(if (isNew) 0f else 1f) }
            LaunchedEffect(book.id) {
                if (appear.value < 1f) {
                    appear.animateTo(1f, androidx.compose.animation.core.tween(durationMillis = 260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                }
            }
            var cardRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
            // The morph must land on the cover itself, not on the card box that also holds the title.
            var coverRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
            Column(
                modifier = Modifier
                    .animateItem(placementSpec = tween(durationMillis = 340, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                    .width(coverWidth)
                    .height(coverHeight + 68.dp)
                    .graphicsLayer {
                        val settle = 0.965f + 0.035f * appear.value
                        scaleX = press * settle
                        scaleY = press * settle
                        alpha = appear.value
                        translationY = (1f - appear.value) * 12.dp.toPx()
                    }
                    .onGloballyPositioned { coords -> cardRect = coords.boundsInWindow() }
                    .clickable(interactionSource = interaction, indication = null) {
                        CoverRectHolder.rect = coverRect ?: cardRect
                        onOpen(book)
                    }
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.onGloballyPositioned { coords ->
                        coverRect = coords.boundsInWindow()
                        CoverRectHolder.rects[book.id] = coords.boundsInWindow()
                    }
                ) {
                    BookCoverView(book = book, cover = cover, width = coverWidth)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = book.title,
                    color = Ink.textPrimary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (book.author.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = book.author,
                        color = Ink.textSecondary,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = progressCaption(book),
                    color = Ink.textFaint,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * The dock's footprint: its 62dp row plus 10dp above and below it, with a little air.
 * A screen that shows the dock reserves this much of its viewport BEFORE it scrolls, so the
 * tail of the list can never sit under the dock and can always be scrolled into view.
 */
val DockReserve = 96.dp

@Composable
fun FloatingDock(selected: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .shadow(18.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0x2BFFFFFF), Color(0x12FFFFFF))))
                .border(1.dp, Brush.verticalGradient(listOf(Ink.glassBorder, Color(0x0AFFFFFF))), shape)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple("المكتبة", Icons.Rounded.MenuBook, 0),
                Triple("الرفوف", Icons.Rounded.GridView, 1),
                Triple("أقرأ الآن", Icons.Rounded.AutoStories, 2),
                Triple("المزيد", Icons.Rounded.MoreHoriz, 3)
            )
            items.forEach { (label, icon, index) ->
                val active = index == selected
                val t by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = tween(durationMillis = 220)
                )
                val dockInteraction = remember { MutableInteractionSource() }
                val dockPressed by dockInteraction.collectIsPressedAsState()
                val dockDip by animateFloatAsState(if (dockPressed) 0.92f else 1f, tween(durationMillis = 110))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { scaleX = dockDip; scaleY = dockDip }
                        .clip(RoundedCornerShape(24.dp))
                        .background(Ink.teal.copy(alpha = 0.15f * t))
                        .clickable(interactionSource = dockInteraction, indication = null) { onSelect(index) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = lerp(Ink.textSecondary, Ink.teal, t),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                scaleX = 1f + 0.07f * t
                                scaleY = 1f + 0.07f * t
                            }
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        color = lerp(Ink.textSecondary, Ink.mint, t)
                    )
                }
            }
        }
    }
}

@Composable
fun SheetHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!visible) return
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(indication = null, interactionSource = interaction) { onDismiss() }
    ) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(Color(0xFF0D1B22))
                    .border(
                        1.dp,
                        Ink.glassBorder,
                        RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
                    )
                    .clickable(indication = null, interactionSource = interaction) {}
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp)
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).width(42.dp).height(4.dp)
                        .clip(RoundedCornerShape(2.dp)).background(Ink.glassFillStrong)
                )
                Spacer(Modifier.height(16.dp))
                content()
            }
        }
    }
}

@Composable
fun SheetTitle(text: String) {
    Text(text, color = Ink.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun ToastBanner(text: String, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier
    ) {
        GlassPanel(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp)) {
            Text(
                text = text,
                color = Ink.mint,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
            )
        }
    }
}

/**
 * RTL-aware seek bar: 0 sits at the right edge, 1 at the left. The thumb and the
 * filled track are drawn from the same fraction, and the value is committed on
 * release (and on tap), so the page can follow the thumb.
 */
@Composable
fun SeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    accent: Color,
    track: Color,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var local by remember { mutableStateOf(progress.coerceIn(0f, 1f)) }
    if (!dragging) local = progress.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val f = (1f - (off.x / size.width.toFloat())).coerceIn(0f, 1f)
                    local = f
                    onSeek(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off ->
                        dragging = true
                        local = (1f - (off.x / size.width.toFloat())).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragging = false
                        onSeek(local)
                    },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        local = (1f - (change.position.x / size.width.toFloat())).coerceIn(0f, 1f)
                    }
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val trackH = 6.dp.toPx()
            drawRoundRect(
                color = track,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH / 2f)
            )
            val thumbX = size.width * (1f - local)
            drawRoundRect(
                color = accent,
                topLeft = Offset(thumbX, cy - trackH / 2f),
                size = Size((size.width - thumbX).coerceAtLeast(0f), trackH),
                cornerRadius = CornerRadius(trackH / 2f)
            )
            drawCircle(color = accent, radius = 7.dp.toPx(), center = Offset(thumbX, cy))
        }
    }
}
