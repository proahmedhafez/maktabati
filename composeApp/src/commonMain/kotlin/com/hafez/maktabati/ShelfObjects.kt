package com.hafez.maktabati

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A shelf is drawn as a shelf: a plank with the books standing on it, then its name and
 * its count. The spines are generated from the book itself (its palette seed and its
 * title), so a book without a cover still gets a real spine instead of a grey box.
 */

/** Stable spine width for a book: 15–22dp, from its id. */
fun spineWidthFor(book: Book): Dp {
    val h = book.id.hashCode() and 0x7fffffff
    return (15 + h % 8).dp
}

/** Stable spine height for a book: 80–105dp, from its id. */
fun spineHeightFor(book: Book): Dp {
    val h = book.id.hashCode() and 0x7fffffff
    return (80 + (h / 8) % 26).dp
}

fun Modifier.dashedBorder(
    color: Color,
    radius: Dp,
    stroke: Dp = 1.5.dp,
    dash: Float = 9f,
    gap: Float = 7f
): Modifier = this.drawBehind {
    val s = stroke.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(s / 2f, s / 2f),
        size = Size(size.width - s, size.height - s),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(width = s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f))
    )
}

@Composable
fun BookSpine(book: Book, width: Dp, height: Dp, lean: Boolean = false) {
    val palette = coverPalette[(book.colorSeed and 0x7fffffff) % coverPalette.size]
    val base = palette.first
    val accent = palette.second
    val shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 1.dp, bottomEnd = 1.dp)
    Box(
        Modifier
            .width(width)
            .height(height)
            .graphicsLayer {
                if (lean) {
                    rotationZ = -8f
                    transformOrigin = TransformOrigin(1f, 1f)
                }
            }
            .shadow(5.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(
                            red = (base.red * 1.55f).coerceAtMost(1f),
                            green = (base.green * 1.55f).coerceAtMost(1f),
                            blue = (base.blue * 1.55f).coerceAtMost(1f)
                        ),
                        base
                    )
                )
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
    ) {
        // Bands top and bottom, the way a bound spine is tooled.
        Box(Modifier.fillMaxWidth().padding(top = 7.dp).height(1.dp).background(accent.copy(alpha = 0.28f)))
        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(1.dp).background(accent.copy(alpha = 0.16f)))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp).height(1.dp).background(accent.copy(alpha = 0.20f)))
        // The title runs down the spine, as it does on a real book.
        Box(Modifier.fillMaxSize()) {
            Text(
                text = book.title,
                color = Color(0xCCFFFFFF),
                fontSize = 6.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .rotate(90f)
                    .width((height - 16.dp).coerceAtLeast(20.dp))
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(12.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))))
        )
    }
}

/** An empty shelf is still a shelf: the plank is there, with room for the books. */
@Composable
private fun ShelfGhostBooks() {
    Row(
        Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(18.dp to 86.dp, 15.dp to 96.dp, 20.dp to 78.dp, 16.dp to 92.dp).forEach { (w, h) ->
            Box(
                Modifier
                    .width(w)
                    .height(h)
                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 1.dp, bottomEnd = 1.dp))
                    .background(Color(0x0DFFFFFF))
                    .border(0.5.dp, Color(0x1AFFFFFF), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 1.dp, bottomEnd = 1.dp))
            )
        }
        Box(Modifier.align(Alignment.Bottom).padding(bottom = 22.dp, start = 8.dp)) {
            Text("رف فاضي", color = Ink.textFaint, fontSize = 9.5.sp)
        }
    }
}

@Composable
private fun ShelfBooksRow(books: List<Book>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = 3.dp
        val roomForChip = 34.dp
        var used = 0.dp
        val shown = ArrayList<Book>(books.size)
        for (book in books) {
            val w = spineWidthFor(book)
            if (used + w + gap > maxWidth - roomForChip) break
            used += w + gap
            shown.add(book)
        }
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom
        ) {
            shown.forEachIndexed { index, book ->
                BookSpine(
                    book = book,
                    width = spineWidthFor(book),
                    height = spineHeightFor(book),
                    lean = index == 3
                )
            }
            if (shown.size < books.size) {
                Box(
                    Modifier
                        .align(Alignment.Bottom)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Ink.glassFillStrong)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text("+" + (books.size - shown.size).ar(), color = Ink.textSecondary, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun ShelfObject(
    title: String,
    books: List<Book>,
    accent: Boolean = false,
    onOpen: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (accent) Brush.verticalGradient(listOf(Ink.teal.copy(alpha = 0.11f), Color(0x08FFFFFF)))
                else Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color(0x08FFFFFF)))
            )
            .border(1.dp, if (accent) Ink.teal.copy(alpha = 0.32f) else Ink.glassBorder, shape)
            .clickable { onOpen() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(108.dp)) {
            if (books.isEmpty()) ShelfGhostBooks() else ShelfBooksRow(books)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x59FFFFFF), Color(0x1FFFFFFF), Color(0x33000000))
                    )
                )
        )
        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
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
                    .clip(RoundedCornerShape(20.dp))
                    .background(Ink.glassFillStrong)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(booksCountLabel(books.size), color = Ink.textSecondary, fontSize = 10.sp)
            }
        }
    }
}

/** The slot a lifted book leaves behind: still a slot, now empty. */
@Composable
fun ShelfGapSlot(width: Dp) {
    Box(
        Modifier
            .width(width)
            .height(width * 1.5f)
            .clip(RoundedCornerShape(12.dp))
            .background(Ink.teal.copy(alpha = 0.07f))
            .dashedBorder(Ink.mint.copy(alpha = 0.55f), 12.dp, 1.6.dp)
    )
}

/** The empty place on a shelf that adds a book to it. */
@Composable
fun ShelfAddSlot(width: Dp, onClick: () -> Unit) {
    Column(Modifier.width(width)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(width * 1.5f)
                .clip(RoundedCornerShape(12.dp))
                .background(Ink.teal.copy(alpha = 0.06f))
                .dashedBorder(Ink.mint.copy(alpha = 0.45f), 12.dp, 1.6.dp)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("+", color = Ink.mint, fontSize = 22.sp)
                Spacer(Modifier.height(4.dp))
                Text("أضف كتابًا", color = Ink.mint.copy(alpha = 0.92f), fontSize = 9.5.sp)
            }
        }
    }
}
