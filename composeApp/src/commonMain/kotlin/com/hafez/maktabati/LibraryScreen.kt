package com.hafez.maktabati

import androidx.compose.animation.animateContentSize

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LibraryScreen(
    data: LibraryData,
    store: LibraryStore,
    onOpenBook: (Book) -> Unit,
    onBookInfo: (Book) -> Unit,
    onImport: () -> Unit,
    onGroup: (String) -> Unit
) {
    var filter by remember { mutableStateOf(0) }
    var sort by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val books = data.books
    val reading = books.count { store.stageOf(it) == 0 }
    val audio = books.filter { it.format == BookFormat.AUDIO }
    val printed = books.filter { it.format != BookFormat.AUDIO }

    val searched = printed.filter {
        query.isBlank() || it.title.contains(query, ignoreCase = true) || it.author.contains(query, ignoreCase = true)
    }
    val filtered = when (filter) {
        1 -> searched.filter { store.stageOf(it) == 0 }
        2 -> searched.filter { store.stageOf(it) == 1 }
        3 -> searched.filter { store.stageOf(it) == 2 }
        else -> searched
    }

    val groups = when (filter) {
        0 -> listOf(
            "progress" to filtered.filter { store.stageOf(it) == 0 },
            "unread" to filtered.filter { store.stageOf(it) == 1 },
            "finished" to filtered.filter { store.stageOf(it) == 2 }
        )
        1 -> listOf("progress" to filtered)
        2 -> listOf("unread" to filtered)
        else -> listOf("finished" to filtered)
    }.map { it.first to sortBooks(it.second, sort, store::orderIndex) }.filter { it.second.isNotEmpty() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val coverWidth = ((maxWidth - 128.dp) / 3f).coerceIn(72.dp, 132.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(bottom = DockReserve),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 20.dp, bottom = 12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("مكتبتي", color = Ink.textPrimary, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = booksCountLabel(books.size) + " \u00B7 " + reading.ar() + " قيد القراءة",
                            color = Ink.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircleIconButton(Icons.Rounded.Search, "بحث", onClick = { searching = !searching; if (!searching) query = "" })
                        CircleIconButton(Icons.Rounded.Add, "استيراد", onImport, tint = Ink.teal)
                    }
                }
            }

            if (searching) {
                item {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.glassFill)
                            .border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Ink.textFaint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            textStyle = TextStyle(color = Ink.textPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(Ink.teal),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (query.isEmpty()) {
                                    Text("ابحث بالعنوان أو المؤلف", color = Ink.textFaint, fontSize = 13.sp)
                                }
                                inner()
                            }
                        )
                        if (query.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Close, "مسح", tint = Ink.textFaint,
                                modifier = Modifier.size(16.dp).clickable { query = "" }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                FilterChips(
                    options = listOf("الكل", "أقرأ الآن", "لم تبدأ", "انتهيت منها"),
                    selected = filter,
                    onSelect = { filter = it }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الترتيب", color = Ink.textFaint, fontSize = 10.sp)
                    Spacer(Modifier.width(10.dp))
                    listOf("آخر قراءة", "الأحدث", "أبجدي").forEachIndexed { index, label ->
                        val active = index == sort
                        // The chosen sort eases its colour in; the shelves re-flow behind it
                        // with the cards' own placement animation instead of jumping.
                        val sortInk by androidx.compose.animation.animateColorAsState(
                            targetValue = if (active) Ink.mint else Ink.textFaint,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 180)
                        )
                        Text(
                            text = label,
                            color = sortInk,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sort = index }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                        if (index < 2) {
                            Text("·", color = Ink.textFaint.copy(alpha = 0.5f), fontSize = 10.sp)
                        }
                    }
                }
            }

            if (audio.isNotEmpty() && filter == 0) {
                item {
                    Spacer(Modifier.height(20.dp))
                    GroupHeader(
                        title = "الصوتيات",
                        count = audio.size,
                        onClick = null
                    )
                    Spacer(Modifier.height(12.dp))
                    AudioStrip(audio = audio, store = store, onOpen = onOpenBook)
                }
            }

            if (groups.isEmpty() && audio.isEmpty()) {
                item {
                    Spacer(Modifier.height(40.dp))
                    EmptyLibrary(onImport = onImport)
                }
            }

            groups.forEach { (kind, groupBooks) ->
                item {
                    Spacer(Modifier.height(20.dp))
                    GroupHeader(
                        title = groupTitle(kind),
                        count = groupBooks.size,
                        onClick = { onGroup(kind) }
                    )
                    Spacer(Modifier.height(14.dp))
                    ShelfRow(
                        books = groupBooks,
                        store = store,
                        onOpen = onOpenBook,
                        coverWidth = coverWidth
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }

            item {
                Text(
                    "أي كتاب من غير غلاف بنعمله غلاف",
                    color = Ink.textFaint,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, start = 30.dp, end = 30.dp)
                )
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
fun GroupHeader(title: String, count: Int, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        verticalAlignment = Alignment.Bottom
    ) {
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(title, color = Ink.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(
                count.ar() + " " + if (count == 1) "كتاب" else "كتب",
                color = Ink.textFaint,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun EmptyLibrary(onImport: () -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("مكتبتك فاضية", color = Ink.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Text(
                "استورد كتبك من الهاتف — PDF أو EPUB — وسيظهر غلاف لكل كتاب حتى لو كان الملف بلا غلاف.",
                color = Ink.textSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Ink.teal.copy(alpha = 0.16f))
                    .border(1.dp, Ink.teal.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .clickable { onImport() }
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, null, tint = Ink.mint, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("استورد من الهاتف", color = Ink.mint, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun AudioStrip(audio: List<Book>, store: LibraryStore, onOpen: (Book) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        audio.forEach { item ->
            var rowRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
            GlassPanel(modifier = Modifier.fillMaxWidth()
                .onGloballyPositioned { rowRect = it.boundsInWindow() }
                .clickable { CoverRectHolder.rect = rowRect; onOpen(item) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookCoverView(book = item, cover = rememberCoverBitmap(store, item), width = 46.dp, showProgress = false)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title, color = Ink.textPrimary, fontSize = 13.sp,
                            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            audioCaption(item),
                            color = Ink.textFaint, fontSize = 10.5.sp
                        )
                    }
                    Icon(Icons.Rounded.Headphones, null, tint = Ink.teal.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

fun audioCaption(book: Book): String {
    val total = book.durationMs
    if (total <= 0L) return percentText(book.percent)
    val pos = book.position.audioMs
    return clockText(pos) + " / " + clockText(total)
}

fun clockText(ms: Long): String {
    val totalSeconds = (ms / 1000L).toInt()
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    val mm = if (h > 0) pad2(m) else m.toString()
    val ss = pad2(s)
    return if (h > 0) h.toString() + ":" + mm + ":" + ss else mm + ":" + ss
}

fun pad2(value: Int): String = if (value < 10) "0" + value else value.toString()

fun sortBooks(books: List<Book>, mode: Int, order: (String) -> Int = { 0 }): List<Book> = when (mode) {
    1 -> books.sortedByDescending { it.addedAt }
    2 -> books.sortedBy { it.title }
    else -> books.sortedBy { order(it.id) }
}
