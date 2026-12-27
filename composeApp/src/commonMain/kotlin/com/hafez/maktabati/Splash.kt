package com.hafez.maktabati

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SplashScreen(reduceMotion: Boolean = false) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val settle by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 620)
    )
    val textIn by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 520, delayMillis = if (reduceMotion) 0 else 160)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Ink.bgTop, Ink.bgMid, Ink.bgBottom)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // soft teal halo behind the mark
        Box(
            modifier = Modifier
                .size(240.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Ink.teal.copy(alpha = 0.13f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .graphicsLayer {
                        scaleX = 0.90f + 0.10f * settle
                        scaleY = 0.90f + 0.10f * settle
                        alpha = settle
                    }
                    .background(Ink.glassFill, RoundedCornerShape(26.dp))
                    .border(1.dp, Ink.teal.copy(alpha = 0.45f), RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = Ink.teal,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(Modifier.height(22.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textIn
                    translationY = (1f - textIn) * 14f
                }
            ) {
            Text(
                "مكتبتي",
                color = Ink.textPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                LibraryTotals.works.groupedAr() + " كتاب من " + LibraryTotals.libraries.ar() + " مكتبة",
                color = Ink.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "في مكان واحد، وتعمل بلا إنترنت",
                color = Ink.textFaint,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
            }
            Spacer(Modifier.height(34.dp))
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Ink.teal, Color.Transparent)
                        ),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(bottom = 26.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "قراءة بلا إنترنت · كتبك ملكك",
                color = Ink.textFaint,
                fontSize = 10.5.sp
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "Maktabati · All rights reserved · Ahmed Abdelhafez",
                color = Ink.textFaint.copy(alpha = 0.62f),
                fontSize = 9.sp
            )
        }
    }
}
