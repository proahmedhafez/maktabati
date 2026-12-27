package com.hafez.maktabati

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import javax.imageio.ImageIO

class DesktopPlatform(override val dataDir: String = defaultDataDir()) : Platform {

    override val reduceMotion: Boolean = System.getenv("MAKTABATI_REDUCE_MOTION") != null

    override val versionName: String = "1.0.0-m1"
    override val platformName: String = "سطح المكتب (JVM)"

    private val pdf by lazy { DesktopPdfEngine() }
    private val audio by lazy { DesktopAudioEngine() }

    override fun pdfEngine(): PdfEngine = pdf
    override fun audioEngine(): AudioEngine = audio
    override fun ttsEngine(): TtsEngine? = null

    override fun log(message: String) {
        println("[maktabati] " + message)
    }

    @Composable
    override fun rememberPicker(onResult: (List<ImportedFile>) -> Unit): () -> Unit {
        val scope = rememberCoroutineScope()
        return {
            scope.launch {
                val files = withContext(Dispatchers.IO) { pickFiles(dataDir) }
                if (files.isNotEmpty()) onResult(files)
            }
        }
    }

    private fun pickFiles(dataDir: String): List<ImportedFile> {
        return try {
            val dialog = FileDialog(null as Frame?, "اختار كتب أو صوتيات", FileDialog.LOAD)
            dialog.isMultipleMode = true
            dialog.isVisible = true
            val chosen = dialog.files ?: emptyArray()
            val incoming = File(File(dataDir), "incoming")
            if (!incoming.exists()) incoming.mkdirs()
            chosen.mapNotNull { file ->
                if (!file.isFile) return@mapNotNull null
                val extension = file.extension.lowercase().ifBlank { "bin" }
                val target = File(incoming, "in" + System.currentTimeMillis().toString(36) + (0..9999).random() + "." + extension)
                file.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                ImportedFile(displayName = file.name, path = target.absolutePath)
            }
        } catch (t: Throwable) {
            log("picker failed: " + t.message)
            emptyList()
        }
    }

    companion object {
        fun defaultDataDir(): String {
            val override = System.getenv("MAKTABATI_DATA_DIR")
            if (!override.isNullOrBlank()) return override
            val home = System.getProperty("user.home")
            return File(home, ".maktabati/library").absolutePath
        }
    }
}

class DesktopAudioEngine : AudioEngine {
    override fun durationMs(path: String): Long = 0L
    override fun prepare(path: String, startMs: Long): Boolean = false
    override fun play() {}
    override fun pause() {}
    override fun seekTo(ms: Long) {}
    override fun release() {}
    override fun positionMs(): Long = 0L
    override fun isPlaying(): Boolean = false
    override fun setSpeed(rate: Float) {}
}

actual fun unzip(bytes: ByteArray): Map<String, ByteArray> {
    val out = mutableMapOf<String, ByteArray>()
    try {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) out[entry.name] = zip.readBytes()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    } catch (t: Throwable) {
    }
    return out
}

actual fun decodeImage(bytes: ByteArray): ImageBitmap? = try {
    val image = ImageIO.read(ByteArrayInputStream(bytes))
    image?.toComposeImageBitmap()
} catch (t: Throwable) {
    null
}

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

private const val MAKTABATI_UA = "Maktabati/1.0 (desktop; reading app; +https://ar.jic.io)"

actual suspend fun httpGetText(url: String): String = withContext(Dispatchers.IO) {
    String(httpGetBytes(url), Charsets.UTF_8)
}

actual suspend fun httpGetBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
    val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
    conn.connectTimeout = 15000
    conn.readTimeout = 30000
    conn.setRequestProperty("User-Agent", MAKTABATI_UA)
    conn.setRequestProperty("Accept", "*/*")
    try {
        val code = conn.responseCode
        if (code !in 200..299) throw java.io.IOException("HTTP " + code + " for " + url)
        conn.inputStream.use { it.readBytes() }
    } finally {
        conn.disconnect()
    }
}

actual suspend fun httpDownloadWithProgress(url: String, onProgress: (Float) -> Unit): ByteArray = withContext(Dispatchers.IO) {
    val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
    conn.connectTimeout = 15000
    conn.readTimeout = 30000
    conn.setRequestProperty("User-Agent", MAKTABATI_UA)
    try {
        val code = conn.responseCode
        if (code !in 200..299) throw java.io.IOException("HTTP " + code + " for " + url)
        val total = conn.contentLengthLong
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var read = 0L
        conn.inputStream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                read += n
                if (total > 0) onProgress((read.toFloat() / total.toFloat()).coerceIn(0f, 1f))
            }
        }
        onProgress(1f)
        out.toByteArray()
    } finally {
        conn.disconnect()
    }
}


