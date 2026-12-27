package com.hafez.maktabati

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BookScreen(
    book: Book,
    data: LibraryData,
    store: LibraryStore,
    onRead: () -> Unit,
    onBack: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftAuthor by remember { mutableStateOf("") }
    val bookmarks = store.bookmarksFor(book.id)
    val cover = rememberCoverBitmap(store, book)

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(Icons.Rounded.ArrowForward, "رجوع", onBack)
            Spacer(Modifier.weight(1f))
            CircleIconButton(
                if (book.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                "المفضلة",
                { store.toggleFavorite(book.id) },
                tint = if (book.favorite) Ink.sand else Ink.textSecondary
            )
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))
            BookCoverView(book = book, cover = cover, width = 148.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                book.title,
                color = Ink.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp)
            )
            if (book.author.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    book.author,
                    color = Ink.textSecondary,
                    fontSize = 12.sp,
                    // Centred on the same box as the title, so a Latin title over an Arabic
                    // author (or the reverse) cannot drift to one side.
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                metaLine(book),
                color = Ink.textFaint,
                fontSize = 10.5.sp
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.height(30.dp).clip(RoundedCornerShape(15.dp))
                    .background(Ink.glassFill)
                    .border(1.dp, Ink.glassBorder, RoundedCornerShape(15.dp))
                    .clickable {
                        draftTitle = book.title
                        draftAuthor = book.author
                        editing = true
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) { Text("تعديل الاسم أو المؤلف", color = Ink.textSecondary, fontSize = 11.5.sp) }
            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(Ink.teal.copy(alpha = 0.18f))
                        .border(1.dp, Ink.teal.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .clickable { onRead() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Ink.mint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (book.started && !book.finished) "أكمل القراءة" else if (book.finished) "اقرأ تاني" else "ابدأ القراءة",
                            color = Ink.mint,
                            fontSize = 13.sp
                        )
                    }
                }
                if (book.started) {
                    Box(
                        Modifier.height(48.dp).clip(RoundedCornerShape(16.dp))
                            .background(Ink.glassFill)
                            .border(1.dp, Ink.glassBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                store.updateBook(book.id) {
                                    it.copy(position = ReadingPosition())
                                }
                                onRead()
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("من الأول", color = Ink.textSecondary, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionBlock(title = "التقدّم") {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(percentText(book.percent), color = Ink.mint, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        Text(positionLine(book), color = Ink.textFaint, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Ink.glassFillStrong)) {
                        Box(Modifier.fillMaxWidth(book.progress).height(3.dp).background(Ink.teal))
                    }
                }
            }

            if (data.shelves.isNotEmpty()) {
                SectionBlock(title = "الرفوف") {
                    Column(Modifier.fillMaxWidth()) {
                        data.shelves.forEach { shelf ->
                            val member = book.shelfIds.contains(shelf.id)
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { store.setShelf(book.id, shelf.id, !member) }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(18.dp).clip(RoundedCornerShape(6.dp))
                                        .background(if (member) Ink.teal.copy(alpha = 0.8f) else Ink.glassFill)
                                        .border(1.dp, if (member) Ink.teal else Ink.glassBorder, RoundedCornerShape(6.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(shelf.name, color = Ink.textPrimary, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            if (bookmarks.isNotEmpty()) {
                SectionBlock(title = "الإشارات") {
                    Column(Modifier.fillMaxWidth()) {
                        bookmarks.forEach { mark ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Bookmark, null, tint = Ink.teal, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(mark.label, color = Ink.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text(
                                    "حذف", color = Ink.danger.copy(alpha = 0.8f), fontSize = 11.sp,
                                    modifier = Modifier.clickable { store.deleteBookmark(mark.id) }
                                )
                            }
                        }
                    }
                }
            }

            book.source?.let { src ->
                SectionBlock(title = "المصدر") {
                    Column(Modifier.fillMaxWidth()) {
                        InfoRow("المكتبة", if (src.library == "ar") "المكتبة العربية · ar.jic.io" else "المكتبة الإنجليزية · en.jic.io")
                        InfoRow("الترخيص", src.licence.ifBlank { "غير محدد" })
                        if (src.attribution.isNotBlank()) InfoRow("النسبة إلى", src.attribution)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "نُسخ هذا العمل من المكتبة المفتوحة ويبقى تحت ترخيص مصدره. المسار داخل المكتبة: " + src.path,
                            color = Ink.textFaint,
                            fontSize = 10.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            SectionBlock(title = "الملف") {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        "الصيغة: " + book.format.name + " \u00B7 الحجم: " + formatSize(book.sizeBytes),
                        color = Ink.textSecondary,
                        fontSize = 11.5.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "يُنسخ الملف الأصلي داخل التطبيق ولا يُعدَّل، فأي تغيير هنا لا يؤثر على ملفك.",
                        color = Ink.textFaint,
                        fontSize = 10.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Ink.glassFill)
                    .border(1.dp, Ink.glassBorder, RoundedCornerShape(16.dp))
                    .clickable { confirmDelete = true },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Delete, null, tint = Ink.danger.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("حذف من المكتبة", color = Ink.danger.copy(alpha = 0.9f), fontSize = 12.5.sp)
                }
            }
        }
    }

    SheetHost(visible = confirmDelete, onDismiss = { confirmDelete = false }) {
        SheetTitle("حذف " + book.title + "؟")
        Spacer(Modifier.height(8.dp))
        Text(
            "سيُحذف من المكتبة مع إشاراته. الملف الأصلي على جهازك لن يتأثر.",
            color = Ink.textSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(Ink.danger.copy(alpha = 0.18f))
                    .border(1.dp, Ink.danger.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .clickable {
                        store.deleteBook(book.id)
                        confirmDelete = false
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) { Text("احذف", color = Ink.danger, fontSize = 13.sp) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(Ink.glassFill)
                    .border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
                    .clickable { confirmDelete = false },
                contentAlignment = Alignment.Center
            ) { Text("رجوع", color = Ink.textSecondary, fontSize = 13.sp) }
        }
    }

    SheetHost(visible = editing, onDismiss = { editing = false }) {
        SheetTitle("الاسم والمؤلف")
        Spacer(Modifier.height(6.dp))
        Text(
            "يُحفظ في مكتبتك فقط. ملف الكتاب نفسه لا يتغير.",
            color = Ink.textFaint,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(14.dp))
        EditField("العنوان", draftTitle) { draftTitle = it }
        Spacer(Modifier.height(10.dp))
        EditField("المؤلف", draftAuthor) { draftAuthor = it }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(Ink.teal.copy(alpha = 0.22f))
                    .border(1.dp, Ink.teal.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .clickable {
                        val t = draftTitle.trim()
                        val a = draftAuthor.trim()
                        if (t.isNotEmpty()) {
                            store.updateBook(book.id) { it.copy(title = t, author = a) }
                        }
                        editing = false
                    },
                contentAlignment = Alignment.Center
            ) { Text("حفظ", color = Ink.teal, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(Ink.glassFill)
                    .border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
                    .clickable { editing = false },
                contentAlignment = Alignment.Center
            ) { Text("إلغاء", color = Ink.textSecondary, fontSize = 13.sp) }
        }
    }
}

@Composable
fun EditField(label: String, value: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Ink.textFaint, fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp))
                .background(Ink.glassFill)
                .border(1.dp, Ink.glassBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = TextStyle(color = Ink.textPrimary, fontSize = 13.sp),
                cursorBrush = SolidColor(Ink.teal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SectionBlock(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Text(title, color = Ink.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) { content() }
        }
        Spacer(Modifier.height(16.dp))
    }
}

fun metaLine(book: Book): String = when (book.format) {
    BookFormat.PDF -> pagesCountLabel(book.totalPages) + " \u00B7 " + formatSize(book.sizeBytes)
    BookFormat.AUDIO -> clockText(book.durationMs) + " \u00B7 صوتي"
    else -> book.totalPages.ar() + " فصل \u00B7 " + formatSize(book.sizeBytes)
}

fun positionLine(book: Book): String = when (book.format) {
    BookFormat.PDF -> "صفحة " + (book.position.page + 1).ar() + " من " + book.totalPages.ar()
    BookFormat.AUDIO -> clockText(book.position.audioMs) + " من " + clockText(book.durationMs)
    else -> "فصل " + (book.position.chapterIndex + 1).ar() + " من " + book.totalPages.ar()
}
