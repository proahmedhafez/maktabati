package com.hafez.maktabati

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hafez.maktabati.res.Res
import com.hafez.maktabati.res.amiri_bold
import com.hafez.maktabati.res.amiri_regular
import com.hafez.maktabati.res.ibm_plex_bold
import com.hafez.maktabati.res.ibm_plex_medium
import com.hafez.maktabati.res.ibm_plex_regular
import com.hafez.maktabati.res.ibm_plex_semibold
import org.jetbrains.compose.resources.Font

object Ink {
    val bgTop = Color(0xFF0B0E10)
    val bgMid = Color(0xFF0D1114)
    val bgBottom = Color(0xFF101518)
    val teal = Color(0xFF45C4AB)
    val mint = Color(0xFF8FD9C9)
    val sand = Color(0xFFE3CBA4)
    val textPrimary = Color(0xFFF2F7F6)
    val textSecondary = Color(0x9EE2F0EE)
    val textFaint = Color(0x66E2F0EE)
    val glassFill = Color(0x14FFFFFF)
    val glassFillStrong = Color(0x1FFFFFFF)
    val glassBorder = Color(0x22FFFFFF)
    val danger = Color(0xFFFF8A80)
}

val coverPalette: List<Pair<Color, Color>> = listOf(
    Color(0xFF0E3B39) to Color(0xFF2FE0C0),
    Color(0xFF16233F) to Color(0xFF7FB2FF),
    Color(0xFF33242A) to Color(0xFFE8C88A),
    Color(0xFF1B2A31) to Color(0xFF9FD6C8),
    Color(0xFF261E3A) to Color(0xFFB9A6FF),
    Color(0xFF1B2E22) to Color(0xFFA8E39B),
    Color(0xFF332A1C) to Color(0xFFE0B060),
    Color(0xFF10262E) to Color(0xFF6FD3E8)
)

@Composable
fun uiFontFamily(): FontFamily = FontFamily(
    Font(Res.font.ibm_plex_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.ibm_plex_medium, FontWeight.Medium, FontStyle.Normal),
    Font(Res.font.ibm_plex_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(Res.font.ibm_plex_bold, FontWeight.Bold, FontStyle.Normal)
)

@Composable
fun bookFontFamily(): FontFamily = FontFamily(
    Font(Res.font.amiri_regular, FontWeight.Normal, FontStyle.Normal),
    Font(Res.font.amiri_bold, FontWeight.Bold, FontStyle.Normal)
)

@Composable
fun MaktabatiTheme(content: @Composable () -> Unit) {
    val ui = uiFontFamily()
    val scheme = darkColorScheme(
        primary = Ink.teal,
        onPrimary = Color(0xFF04211C),
        secondary = Ink.sand,
        onSecondary = Color(0xFF241B08),
        background = Ink.bgTop,
        onBackground = Ink.textPrimary,
        surface = Color(0xFF0D1A20),
        onSurface = Ink.textPrimary,
        surfaceVariant = Color(0xFF14262E),
        onSurfaceVariant = Ink.textSecondary,
        outline = Ink.glassBorder,
        error = Ink.danger
    )
    val typography = Typography(
        displaySmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp)
    )
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}

/** Reading surfaces: dark, light and paper. */
data class ReaderPalette(
    val name: String,
    val background: Color,
    val text: Color,
    val muted: Color,
    val chrome: Color,
    val accent: Color
)

val readerPalettes = listOf(
    ReaderPalette("داكن", Color(0xFF0B151A), Color(0xFFE7EFEE), Color(0x99E7EFEE), Color(0xFF0F1E25), Ink.teal),
    ReaderPalette("فاتح", Color(0xFFF6F7F5), Color(0xFF15201F), Color(0x9915201F), Color(0xFFFFFFFF), Color(0xFF0E8C79)),
    ReaderPalette("ورقي", Color(0xFFF2E8D5), Color(0xFF2A2318), Color(0x992A2318), Color(0xFFFBF3E3), Color(0xFF8A6A32))
)
