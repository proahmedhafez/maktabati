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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One row of the shelves screen: a shelf, its name and the books that are on it. */
data class ShelfCardData(
    val key: String,
    val title: String,
    val books: List<Book>,
    val shelf: Shelf? = null
)

/** The shelves screen's rows. A card's books and the shelf's own list come from the same
 *  query ([shelfBooks]), so the count on the card is the size of what the shelf shows. */
fun shelfCards(data: LibraryData): List<ShelfCardData> = buildList {
    add(ShelfCardData("progress", smartShelfName("progress"), shelfBooks(data, "progress")))
    add(ShelfCardData("finished", smartShelfName("finished"), shelfBooks(data, "finished")))
    add(ShelfCardData("unread", smartShelfName("unread"), shelfBooks(data, "unread")))
    add(ShelfCardData("favorite", smartShelfName("favorite"), shelfBooks(data, "favorite")))
    if (data.books.any { it.format == BookFormat.AUDIO }) {
        add(ShelfCardData("audio", smartShelfName("audio"), shelfBooks(data, "audio")))
    }
    data.shelves.forEach { shelf ->
        add(ShelfCardData(shelf.id, shelf.name, shelfBooks(data, shelf.id), shelf))
    }
}

/** One number for the shelf count everywhere: the shelves screen builds these cards. */
fun shelfCardCount(data: LibraryData): Int = shelfCards(data).size

@Composable
fun ShelvesScreen(
    data: LibraryData,
    store: LibraryStore,
    onShelf: (Shelf) -> Unit,
    onCreateShelf: (String) -> Unit,
    onImport: () -> Unit = {},
    onOpenBook: (Book) -> Unit = {}
) {
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val printed = data.books
    val cards = buildList {
        add(ShelfCardData("progress", smartShelfName("progress"), printed.filter { it.inProgress }))
        add(ShelfCardData("finished", smartShelfName("finished"), printed.filter { it.finished }))
        add(ShelfCardData("unread", smartShelfName("unread"), printed.filter { !it.started }))
        add(ShelfCardData("favorite", smartShelfName("favorite"), printed.filter { it.favorite }))
        val audio = printed.filter { it.format == BookFormat.AUDIO }
        if (audio.isNotEmpty()) add(ShelfCardData("audio", smartShelfName("audio"), audio))
        data.shelves.forEach { shelf ->
            add(ShelfCardData(shelf.id, shelf.name, printed.filter { it.shelfIds.contains(shelf.id) }, shelf))
        }
    }

    val shown = if (query.isBlank()) cards else cards.filter { c ->
        c.title.contains(query, ignoreCase = true) || c.books.any { it.title.contains(query, ignoreCase = true) }
    }
    val recent = remember(data.books) { data.books.sortedByDescending { it.addedAt }.take(5) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(bottom = 92.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("الرفوف", color = Ink.textPrimary, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        shelfCountLabel(shelfCardCount(data)) + " \u00B7 " + booksCountLabel(printed.size),
                        color = Ink.textSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircleIconButton(Icons.Rounded.Search, "بحث", onClick = { searching = !searching; if (!searching) query = "" })
                    CircleIconButton(Icons.Rounded.Add, "استيراد", onImport, tint = Ink.teal)
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (searching) {
            item {
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                Text("ابحث في رفوفك", color = Ink.textFaint, fontSize = 13.sp)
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

        if (recent.isNotEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("أضيف حديثًا", color = Ink.textSecondary, fontSize = 11.5.sp)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(recent, key = { it.id }) { book ->
                            Column(
                                Modifier.width(66.dp).clickable { onOpenBook(book) }
                            ) {
                                BookCoverView(
                                    book = book,
                                    cover = rememberCoverBitmap(store, book),
                                    width = 66.dp,
                                    showProgress = false
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    book.title,
                                    color = Ink.textSecondary,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        items(shown, key = { it.key }) { card ->
            ShelfObject(
                title = card.title,
                books = card.books,
                accent = card.key == "progress",
                onOpen = {
                    if (card.shelf != null) onShelf(card.shelf)
                    else onShelf(Shelf(id = card.key, name = card.title))
                }
            )
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Ink.glassFill)
                    .border(1.dp, Ink.glassBorder, RoundedCornerShape(22.dp))
                    .clickable { showCreate = true },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(17.dp))
                            .background(Ink.teal.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = Ink.mint, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("رف جديد", color = Ink.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Text("سمّه واختر كتبه", color = Ink.textFaint, fontSize = 10.5.sp)
                    }
                }
            }
        }
    }

    SheetHost(visible = showCreate, onDismiss = { showCreate = false }) {
        SheetTitle("رف جديد")
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp))
                .background(Ink.glassFill).border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = newName,
                onValueChange = { newName = it },
                textStyle = TextStyle(color = Ink.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(Ink.teal),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (newName.isEmpty()) Text("اسم الرف", color = Ink.textFaint, fontSize = 14.sp)
                    inner()
                }
            )
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp))
                .background(if (newName.isBlank()) Ink.glassFill else Ink.teal.copy(alpha = 0.18f))
                .border(1.dp, if (newName.isBlank()) Ink.glassBorder else Ink.teal.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .clickable(enabled = newName.isNotBlank()) {
                    onCreateShelf(newName)
                    newName = ""
                    showCreate = false
                },
            contentAlignment = Alignment.Center
        ) {
            Text("إنشاء الرف", color = if (newName.isBlank()) Ink.textFaint else Ink.mint, fontSize = 14.sp)
        }
    }
}

@Composable
fun BookGridScreen(
    title: String,
    subtitle: String,
    books: List<Book>,
    store: LibraryStore,
    onOpen: (Book) -> Unit,
    onInfo: (Book) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 22.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(Icons.Rounded.ArrowForward, "رجوع", onBack)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = Ink.textPrimary, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Ink.textSecondary, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Text(
                    "لا توجد كتب هنا بعد",
                    color = Ink.textFaint,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 60.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(books, key = { it.id }) { book ->
                    Column(Modifier.clickable { onInfo(book) }) {
                        BookCoverView(
                            book = book,
                            cover = rememberCoverBitmap(store, book),
                            width = 96.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            book.title, color = Ink.textPrimary, fontSize = 11.sp,
                            maxLines = 2, lineHeight = 15.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(progressCaption(book), color = Ink.textFaint, fontSize = 9.5.sp)
                    }
                }
            }
        }
    }
}
