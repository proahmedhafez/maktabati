package com.hafez.maktabati

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    val platform = remember { DesktopPlatform() }
    Window(
        onCloseRequest = ::exitApplication,
        title = "مكتبتي",
        state = rememberWindowState(
            width = (System.getenv("MAKTABATI_W")?.toFloatOrNull() ?: 420f).dp,
            height = (System.getenv("MAKTABATI_H")?.toFloatOrNull() ?: 880f).dp
        )
    ) {
        App(
            platform,
            autoOpen = System.getenv("MAKTABATI_OPEN"),
            holdSplash = System.getenv("MAKTABATI_SPLASH") != null
        )
    }
}
