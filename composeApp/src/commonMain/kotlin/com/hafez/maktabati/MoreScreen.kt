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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MoreScreen(data: LibraryData, store: LibraryStore, platform: Platform, onImport: () -> Unit, onOnline: () -> Unit = {}) {
    val tts = remember { platform.ttsEngine() }
    var selectedVoice by remember { mutableStateOf(tts?.selectedVoiceName() ?: "") }
    val totalBytes = data.books.sumOf { it.sizeBytes }
    val marks = data.bookmarks.size

    Column(
        // The dock's space is taken out of the viewport, not added inside the scroll: a
        // bottom padding inside a scroll is only reachable when the content already scrolls.
        Modifier.fillMaxSize().padding(bottom = DockReserve).verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(10.dp))

        Box(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Ink.glassFill)
                .border(1.dp, Ink.glassBorder, RoundedCornerShape(16.dp))
                .clickable { onOnline() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Public, null, tint = Ink.teal, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("المكتبة الإلكترونية", color = Ink.textPrimary, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(10.dp))

        Text(
            "المزيد",
            color = Ink.textPrimary,
            fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 22.dp)
        )
        Spacer(Modifier.height(16.dp))

        SectionBlock(title = "المكتبة") {
            Column(Modifier.fillMaxWidth()) {
                // A row like the others, not a button floating above the title: it is one more
                // place in the library, so it sits in the same list with the same shape.
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onOnline() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("المكتبة الإلكترونية", color = Ink.textSecondary, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text("استعراض", color = Ink.teal, fontSize = 12.sp)
                }
                InfoRow("الكتب", booksCountLabel(data.books.size))
                InfoRow("الإشارات", if (marks == 0) "لا إشارات" else marks.ar())
                InfoRow("المساحة المستخدمة", formatSize(totalBytes))
                InfoRow("الرفوف", shelfCountLabel(shelfCardCount(data)))
            }
        }

        Box(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Ink.teal.copy(alpha = 0.16f))
                .border(1.dp, Ink.teal.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .clickable { onImport() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, null, tint = Ink.mint, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("استيراد كتب أو صوتيات", color = Ink.mint, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(20.dp))

        if (tts != null) {
            SectionBlock(title = "صوت القراءة") {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        "يستخدم صوت الجهاز العربي. اختر الصوت الأنسب لك.",
                        color = Ink.textFaint,
                        fontSize = 10.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    val voices = tts.voiceNames()
                    if (voices.isEmpty()) {
                        Text("لا توجد أصوات عربية مثبَّتة على الجهاز.", color = Ink.textSecondary, fontSize = 11.5.sp)
                    } else {
                        voices.forEachIndexed { index, name ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { tts.selectVoice(index); selectedVoice = tts.selectedVoiceName() }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(16.dp).clip(RoundedCornerShape(8.dp))
                                        .background(if (name == selectedVoice) Ink.teal else Ink.glassFill)
                                        .border(1.dp, if (name == selectedVoice) Ink.teal else Ink.glassBorder, RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(name, color = Ink.textPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        SectionBlock(title = "التطبيق") {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("الإصدار", color = Ink.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
            ) {
                Text(platform.versionName, color = Ink.textPrimary, fontSize = 12.sp)
            }
        }
                InfoRow("النظام", platform.platformName)
                InfoRow("الوضع", "يعمل دون إنترنت بالكامل")
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            "تُنسخ ملفاتك داخل التطبيق ولا تُعدَّل في مكانها، ولا يُرفع أي شيء إلى أي خادم.",
            color = Ink.textFaint,
            fontSize = 10.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 26.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Maktabati · All rights reserved · Ahmed Abdelhafez",
            color = Ink.textFaint.copy(alpha = 0.75f),
            fontSize = 9.5.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Ink.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = Ink.textPrimary, fontSize = 12.sp)
    }
}
