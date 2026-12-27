package com.hafez.maktabati

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The name a built-in shelf carries everywhere it is shown. */
fun smartShelfName(kind: String): String = when (kind) {
    "progress" -> "أقرأ الآن"
    "finished" -> "انتهيت منها"
    "unread" -> "لم تبدأ"
    "favorite" -> "المفضلة"
    "audio" -> "الصوتيات"
    else -> "كل الكتب"
}

/**
 * One shelf opened: its books as covers with their titles and authors, an empty slot that
 * puts another book on this shelf, and a tap that takes a book off the shelf and opens it.
 */
@Composable
fun ShelfScreen(
    shelf: Shelf?,
    title: String,
    books: List<Book>,
    allBooks: List<Book>,
    store: LibraryStore,
    reduceMotion: Boolean,
    onOpen: (Book) -> Unit,
    onBack: () -> Unit
) {
    var addSheet by remember { mutableStateOf(false) }
    var lifting by remember { mutableStateOf<Book?>(null) }
    var liftRect by remember { mutableStateOf<Rect?>(null) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val shelfId = shelf?.id

    fun openBook(book: Book, rect: Rect?) {
        CoverRectHolder.rect = rect
        if (reduceMotion || rect == null) {
            onOpen(book)
            return
        }
        lifting = book
        liftRect = rect
        scope.launch {
            lift.snapTo(0f)
            lift.animateTo(1f, tween(durationMillis = 210, easing = FastOutSlowInEasing))
            onOpen(book)
            lift.snapTo(0f)
            lifting = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val coverWidth = ((maxWidth - 40.dp - 28.dp) / 3f).coerceIn(78.dp, 126.dp)

        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 22.dp, top = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleIconButton(Icons.Rounded.ArrowForward, "رجوع", onBack)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Ink.textPrimary, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text(booksCountLabel(books.size), color = Ink.textSecondary, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(books, key = { it.id }) { book ->
                    var coverRect by remember { mutableStateOf<Rect?>(null) }
                    val lifted = lifting?.id == book.id
                    Column(
                        Modifier.clickable { openBook(book, coverRect) }
                    ) {
                        Box(
                            Modifier.onGloballyPositioned { coords ->
                                coverRect = coords.boundsInWindow()
                                CoverRectHolder.rects[book.id] = coords.boundsInWindow()
                            }
                        ) {
                            if (lifted) {
                                ShelfGapSlot(coverWidth)
                            } else {
                                BookCoverView(
                                    book = book,
                                    cover = rememberCoverBitmap(store, book),
                                    width = coverWidth
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            book.title, color = Ink.textPrimary, fontSize = 11.sp,
                            lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (book.author.isNotBlank()) book.author else progressCaption(book),
                            color = Ink.textFaint, fontSize = 9.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (shelfId != null) {
                    item {
                        ShelfAddSlot(width = coverWidth) { addSheet = true }
                    }
                }
            }
        }

        // The book comes off the shelf: the slot stays empty, the shelf dims, the book lifts.
        val liftedBook = lifting
        val from = liftRect
        if (liftedBook != null && from != null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * lift.value)))
            val w = with(density) { from.width.toDp() }
            Box(
                Modifier
                    .offset { IntOffset(from.left.roundToInt(), from.top.roundToInt()) }
                    .size(w, w * 1.5f)
                    .graphicsLayer {
                        val s = 1f + 0.10f * lift.value
                        scaleX = s
                        scaleY = s
                        rotationZ = -2f * lift.value
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
            ) {
                BookCoverView(
                    book = liftedBook,
                    cover = rememberCoverBitmap(store, liftedBook),
                    width = w,
                    showProgress = false
                )
            }
        }
    }

    SheetHost(visible = addSheet, onDismiss = { addSheet = false }) {
        SheetTitle("كتب الرف")
        Spacer(Modifier.height(6.dp))
        Text(
            "اضغط كتابًا لتدخله «" + title + "» أو تخرجه منها.",
            color = Ink.textFaint,
            fontSize = 11.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(12.dp))
        if (allBooks.isEmpty()) {
            Text("لا كتب في مكتبتك بعد.", color = Ink.textFaint, fontSize = 12.sp)
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                items(allBooks, key = { it.id }) { book ->
                    val member = shelfId != null && book.shelfIds.contains(shelfId)
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(enabled = shelfId != null) {
                                if (shelfId != null) store.setShelf(book.id, shelfId, !member)
                            }
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BookCoverView(
                            book = book,
                            cover = rememberCoverBitmap(store, book),
                            width = 28.dp,
                            showProgress = false
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                book.title, color = Ink.textPrimary, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            if (book.author.isNotBlank()) {
                                Text(
                                    book.author, color = Ink.textFaint, fontSize = 9.5.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier.size(20.dp).clip(RoundedCornerShape(7.dp))
                                .background(if (member) Ink.teal.copy(alpha = 0.85f) else Ink.glassFill)
                                .border(
                                    1.dp,
                                    if (member) Ink.teal else Ink.glassBorder,
                                    RoundedCornerShape(7.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (member) {
                                Icon(
                                    Icons.Rounded.Check, null, tint = Color(0xFF08120F),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
