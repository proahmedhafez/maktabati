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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun AudioPlayerScreen(book: Book, store: LibraryStore, platform: Platform, onClose: () -> Unit) {
    val engine = remember { platform.audioEngine() }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf(book.position.audioMs) }
    var duration by remember { mutableStateOf(book.durationMs) }
    var prepared by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val cover = rememberCoverBitmap(store, book)

    DisposableEffect(book.id) {
        val path = store.bookFile(book).toString()
        val d = engine.durationMs(path)
        if (d > 0L) duration = d
        prepared = engine.prepare(path, book.position.audioMs)
        onDispose {
            engine.release()
            playing = false
        }
    }

    LaunchedEffect(prepared) {
        while (true) {
            if (prepared && engine.isPlaying()) {
                position = engine.positionMs()
            }
            delay(400)
        }
    }

    LaunchedEffect(position) {
        if (position <= 0L) return@LaunchedEffect
        delay(1200)
        store.updateBook(book.id) {
            it.copy(
                position = it.position.copy(audioMs = position, updatedAt = currentTimeMillis()),
                durationMs = duration,
                lastOpenedAt = currentTimeMillis()
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(Icons.Rounded.ArrowForward, "رجوع", onClose)
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            BookCoverView(book = book, cover = cover, width = 176.dp)
            Spacer(Modifier.height(26.dp))
            Text(
                book.title,
                color = Ink.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            if (book.author.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(book.author, color = Ink.textSecondary, fontSize = 12.sp)
            }
            Spacer(Modifier.height(26.dp))

            if (!prepared) {
                Text("مش قادر يفتح الملف الصوتي ده.", color = Ink.danger, fontSize = 12.sp)
            }

            Slider(
                value = if (dragging) dragValue else {
                    if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
                },
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = {
                    if (duration > 0L) {
                        val target = (dragValue * duration).toLong()
                        engine.seekTo(target)
                        position = target
                    }
                    dragging = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = Ink.teal,
                    activeTrackColor = Ink.teal,
                    inactiveTrackColor = Ink.glassFillStrong
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth()) {
                Text(clockText(position), color = Ink.textFaint, fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                Text(clockText(duration), color = Ink.textFaint, fontSize = 10.sp)
            }
            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(23.dp)).background(Ink.glassFill)
                        .border(1.dp, Ink.glassBorder, RoundedCornerShape(23.dp))
                        .clickable {
                            val target = (position - 15000L).coerceAtLeast(0L)
                            engine.seekTo(target); position = target
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Replay10, "رجوع ١٥ ثانية", tint = Ink.textPrimary, modifier = Modifier.size(20.dp)) }

                Box(
                    Modifier.size(66.dp).clip(RoundedCornerShape(33.dp))
                        .background(Ink.teal.copy(alpha = 0.18f))
                        .border(1.dp, Ink.teal.copy(alpha = 0.55f), RoundedCornerShape(33.dp))
                        .clickable {
                            if (playing) {
                                engine.pause(); playing = false
                            } else {
                                engine.play(); playing = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (playing) "إيقاف مؤقت" else "تشغيل",
                        tint = Ink.mint,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(23.dp)).background(Ink.glassFill)
                        .border(1.dp, Ink.glassBorder, RoundedCornerShape(23.dp))
                        .clickable {
                            val target = (position + 15000L).coerceAtMost(if (duration > 0) duration else position + 15000L)
                            engine.seekTo(target); position = target
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Forward10, "تقديم ١٥ ثانية", tint = Ink.textPrimary, modifier = Modifier.size(20.dp)) }
            }

            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { rate ->
                    val active = kotlin.math.abs(rate - speed) < 0.01f
                    Box(
                        Modifier.clip(RoundedCornerShape(14.dp))
                            .background(if (active) Ink.teal.copy(alpha = 0.16f) else Ink.glassFill)
                            .border(1.dp, if (active) Ink.teal.copy(alpha = 0.5f) else Ink.glassBorder, RoundedCornerShape(14.dp))
                            .clickable { speed = rate; engine.setSpeed(rate) }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Text(
                            if (rate == 1f) "١×" else rate.toString().replace(".", "٫") + "×",
                            color = if (active) Ink.mint else Ink.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                "يُحفظ موضع الاستماع تلقائيًا.",
                color = Ink.textFaint,
                fontSize = 10.5.sp,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }
    }
}
