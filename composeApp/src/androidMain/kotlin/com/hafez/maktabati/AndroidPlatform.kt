package com.hafez.maktabati

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

class AndroidPlatform(private val context: Context) : Platform {

    override val reduceMotion: Boolean = try {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    } catch (t: Throwable) {
        false
    }

    override val dataDir: String = File(context.filesDir, "library").absolutePath

    override val versionName: String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0-m1"
    } catch (t: Throwable) {
        "1.0.0-m1"
    }

    override val platformName: String = "أندرويد " + android.os.Build.VERSION.RELEASE

    private val pdf by lazy {
        try {
            PDFBoxResourceLoader.init(context)
        } catch (t: Throwable) {
            log("pdfbox init failed: " + t.message)
        }
        AndroidPdfEngine()
    }

    private val audio by lazy { AndroidAudioEngine() }
    private val tts by lazy { AndroidTts(context) }

    override fun pdfEngine(): PdfEngine = pdf
    override fun audioEngine(): AudioEngine = audio
    override fun ttsEngine(): TtsEngine = tts

    override fun log(message: String) {
        android.util.Log.d("Maktabati", message)
    }

    @Composable
    override fun rememberPicker(onResult: (List<ImportedFile>) -> Unit): () -> Unit {
        val scope = rememberCoroutineScope()
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
            scope.launch {
                val files = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri -> copyIntoIncoming(uri) }
                }
                onResult(files)
            }
        }
        return {
            launcher.launch(
                arrayOf(
                    "application/pdf",
                    "application/epub+zip",
                    "text/plain",
                    "audio/*",
                    "application/octet-stream"
                )
            )
        }
    }

    private fun copyIntoIncoming(uri: Uri): ImportedFile? {
        return try {
            val resolver = context.contentResolver
            var displayName = "book"
            try {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) displayName = cursor.getString(index) ?: displayName
                    }
                }
            } catch (t: Throwable) {
                log("display name failed: " + t.message)
            }
            val extension = displayName.substringAfterLast('.', "").lowercase().ifBlank { "bin" }
            val incoming = File(File(dataDir), "incoming")
            if (!incoming.exists()) incoming.mkdirs()
            val target = File(incoming, "in" + System.currentTimeMillis().toString(36) + (0..9999).random() + "." + extension)
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            ImportedFile(displayName = displayName, path = target.absolutePath)
        } catch (t: Throwable) {
            log("copy failed: " + t.message)
            null
        }
    }
}

class AndroidAudioEngine : AudioEngine {
    private var player: MediaPlayer? = null
    private var rate: Float = 1f

    override fun durationMs(path: String): Long = try {
        val mp = MediaPlayer()
        mp.setDataSource(path)
        mp.prepare()
        val duration = mp.duration.toLong()
        mp.release()
        duration
    } catch (t: Throwable) {
        0L
    }

    override fun prepare(path: String, startMs: Long): Boolean = try {
        player?.release()
        val mp = MediaPlayer()
        mp.setDataSource(path)
        mp.prepare()
        if (startMs > 0L) mp.seekTo(startMs.toInt())
        player = mp
        true
    } catch (t: Throwable) {
        player = null
        false
    }

    override fun play() {
        player?.start()
        applyRate()
    }

    override fun pause() {
        try { player?.pause() } catch (t: Throwable) { }
    }

    override fun seekTo(ms: Long) {
        try { player?.seekTo(ms.toInt()) } catch (t: Throwable) { }
    }

    override fun release() {
        try { player?.release() } catch (t: Throwable) { }
        player = null
    }

    override fun positionMs(): Long = try { player?.currentPosition?.toLong() ?: 0L } catch (t: Throwable) { 0L }

    override fun isPlaying(): Boolean = try { player?.isPlaying ?: false } catch (t: Throwable) { false }

    override fun setSpeed(rate: Float) {
        this.rate = rate
        applyRate()
    }

    private fun applyRate() {
        val mp = player ?: return
        try {
            val playing = mp.isPlaying
            if (playing) {
                mp.playbackParams = PlaybackParams().setSpeed(rate).setPitch(1f)
            }
        } catch (t: Throwable) {
        }
    }
}

class AndroidTts(context: Context) : TtsEngine {
    private var ready = false
    private var arabicVoices: List<Voice> = emptyList()
    private var currentName: String = "صوت الجهاز"
    private var engine: TextToSpeech? = null

    init {
        val created = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                val tts = engine ?: return@TextToSpeech
                try {
                    tts.setLanguage(Locale("ar"))
                    arabicVoices = tts.voices?.filter { it.locale.language == "ar" }?.sortedBy { it.name } ?: emptyList()
                    val chosen = arabicVoices.firstOrNull { !it.isNetworkConnectionRequired } ?: arabicVoices.firstOrNull()
                    if (chosen != null) {
                        tts.voice = chosen
                        currentName = chosen.name
                    }
                } catch (t: Throwable) {
                }
            }
        }
        engine = created
    }

    override fun voiceNames(): List<String> =
        if (arabicVoices.isEmpty()) listOf("صوت الجهاز العربي") else arabicVoices.map { it.name }

    override fun selectedVoiceName(): String = currentName

    override fun selectVoice(index: Int) {
        val voice = arabicVoices.getOrNull(index) ?: return
        try {
            engine?.voice = voice
            currentName = voice.name
        } catch (t: Throwable) {
        }
    }

    override fun speak(text: String, rate: Float): Boolean {
        val tts = engine ?: return false
        if (!ready) return false
        return try {
            tts.setSpeechRate(rate)
            val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "maktabati")
            result == TextToSpeech.SUCCESS
        } catch (t: Throwable) {
            false
        }
    }

    override fun stop() {
        try { engine?.stop() } catch (t: Throwable) { }
    }

    override fun isSpeaking(): Boolean = try { engine?.isSpeaking ?: false } catch (t: Throwable) { false }
}

actual fun unzip(bytes: ByteArray): Map<String, ByteArray> {
    val out = mutableMapOf<String, ByteArray>()
    try {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    out[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    } catch (t: Throwable) {
    }
    return out
}

actual fun decodeImage(bytes: ByteArray): ImageBitmap? = try {
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
} catch (t: Throwable) {
    null
}

@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled) { onBack() }
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

private const val MAKTABATI_UA = "Maktabati/1.0 (Android; reading app; +https://ar.jic.io)"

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


