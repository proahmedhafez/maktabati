package com.hafez.maktabati

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * First run: a short welcome, then the halls he cares about.
 * Skippable at any point, and the local library is always behind it.
 */
@Composable
fun SetupScreen(
    reduceMotion: Boolean = false,
    onDone: (List<String>) -> Unit,
    onSkip: () -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var picked by remember { mutableStateOf(listOf<String>()) }

    var appear by remember(step) { mutableStateOf(false) }
    LaunchedEffect(step) { appear = true }
    val enter by animateFloatAsState(
        targetValue = if (appear) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 260)
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Ink.bgTop, Ink.bgMid, Ink.bgBottom)))
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 22.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Text(
                    "تخطّي",
                    color = Ink.textFaint,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { onSkip() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Box(Modifier.weight(1f).graphicsLayer { alpha = enter; translationY = (1f - enter) * 16f }) {
                if (step == 0) WelcomeStep() else InterestsStep(picked = picked, onToggle = { id ->
                    picked = if (picked.contains(id)) picked - id else picked + id
                })
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = if (step == 0) "ابدأ" else "تم",
                enabled = true
            ) {
                if (step == 0) step = 1 else onDone(picked)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (step == 0) "الإعداد دقيقة واحدة، وتقدر تخطّيه" else "اختياراتك ترتّب الرفوف، وتقدر تغيّرها وقت ما تشاء",
                color = Ink.textFaint,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(78.dp)
                .background(Ink.glassFill, RoundedCornerShape(24.dp))
                .border(1.dp, Ink.teal.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = Ink.teal, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text("أهلًا بك في مكتبتي", color = Ink.textPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            LibraryTotals.works.groupedAr() + " كتاب من " + LibraryTotals.libraries.ar() + " مكتبة مفتوحة،\n" +
                "ومكتبتك الخاصة، في مكان واحد.",
            color = Ink.textSecondary,
            fontSize = 13.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "ملفاتك تبقى على جهازك، والقراءة تعمل بلا إنترنت.",
            color = Ink.textFaint,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InterestsStep(picked: List<String>, onToggle: (String) -> Unit) {
    val plain = OnlineShelves.all.filter { !it.religious }
    val religious = OnlineShelves.all.filter { it.religious }
    Column(Modifier.fillMaxSize()) {
        Text("وش تحب تقرأ؟", color = Ink.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "اختر اللي يهمّك، ونقدّم رفوفه أول ما تفتح المكتبة الإلكترونية.",
            color = Ink.textSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)
        ) {
            items(plain, key = { it.id }) { shelf ->
                HallChip(shelf.title, picked.contains(shelf.id)) { onToggle(shelf.id) }
            }
            item(span = { GridItemSpan(2) }) {
                Text(
                    "كتب دينية",
                    color = Ink.textFaint,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(religious, key = { it.id }) { shelf ->
                HallChip(shelf.title, picked.contains(shelf.id)) { onToggle(shelf.id) }
            }
        }
    }
}

@Composable
private fun HallChip(title: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(
                if (selected) Ink.teal.copy(alpha = 0.16f) else Ink.glassFill,
                shape
            )
            .border(1.dp, if (selected) Ink.teal.copy(alpha = 0.55f) else Ink.glassBorder, shape)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Ink.mint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            title,
            color = if (selected) Ink.textPrimary else Ink.textSecondary,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(
                if (enabled) Brush.horizontalGradient(listOf(Ink.teal, Ink.mint))
                else Brush.horizontalGradient(listOf(Ink.glassFillStrong, Ink.glassFillStrong)),
                shape
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) Ink.bgTop else Ink.textFaint,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
