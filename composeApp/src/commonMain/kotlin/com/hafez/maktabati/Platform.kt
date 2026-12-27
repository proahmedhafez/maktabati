package com.hafez.maktabati

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** A file the platform already copied into the app's own storage. */
data class ImportedFile(val displayName: String, val path: String)

interface PdfDoc {
    val pageCount: Int
    val title: String?
    val author: String?
    fun renderPage(index: Int, widthPx: Int): ImageBitmap?
    fun outline(): List<TocEntry>
    fun pageText(index: Int): String
    fun close()
}

interface PdfEngine {
    fun open(path: String): PdfDoc?
}

interface AudioEngine {
    fun durationMs(path: String): Long
    fun prepare(path: String, startMs: Long): Boolean
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    fun release()
    fun positionMs(): Long
    fun isPlaying(): Boolean
    fun setSpeed(rate: Float)
}

interface TtsEngine {
    fun voiceNames(): List<String>
    fun selectedVoiceName(): String
    fun selectVoice(index: Int)
    fun speak(text: String, rate: Float): Boolean
    fun stop()
    fun isSpeaking(): Boolean
}

interface Platform {
    val dataDir: String
    val versionName: String
    val platformName: String
    fun pdfEngine(): PdfEngine
    fun audioEngine(): AudioEngine
    fun ttsEngine(): TtsEngine?
    /** Returns a launcher the UI calls to open the system file picker. */
    @Composable
    fun rememberPicker(onResult: (List<ImportedFile>) -> Unit): () -> Unit
    fun log(message: String)
    /** True when the OS asks apps to avoid animation. */
    val reduceMotion: Boolean
}

expect fun unzip(bytes: ByteArray): Map<String, ByteArray>

expect fun decodeImage(bytes: ByteArray): ImageBitmap?

@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)

expect fun currentTimeMillis(): Long

/** Plain HTTP GET returning the body as UTF-8 text. Runs off the main thread. */
expect suspend fun httpGetText(url: String): String

/** Plain HTTP GET returning raw bytes (used for downloading book text). */
expect suspend fun httpGetBytes(url: String): ByteArray

/** Debug hook: a seek fraction to apply on open, or null. Desktop reads an env var. */

/** HTTP GET that reports progress 0..1 as bytes arrive (content-length based). */
expect suspend fun httpDownloadWithProgress(url: String, onProgress: (Float) -> Unit): ByteArray


/**
 * A cancelled load is not a failure. Catching Throwable around suspend work also catches
 * cancellation, which both shows the user a bogus error and keeps the coroutine alive.
 */
internal fun Throwable.rethrowIfCancelled() {
    if (this is kotlinx.coroutines.CancellationException) throw this
}
