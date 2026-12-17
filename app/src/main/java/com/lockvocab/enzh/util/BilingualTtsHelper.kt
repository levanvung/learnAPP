package com.lockvocab.enzh.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import org.json.JSONObject
import java.util.Locale

/** Each entry is an independently decodable AAC / MP4 file inside an uncompressed asset.
 * Match the spoken text, never a word ID that may have been reassigned by a custom deck. */
internal data class VoiceClip(val file: String, val offset: Long, val length: Long)

internal class VoiceLibrary(private val app: Context) {
    private val index by lazy {
        app.assets.open("voice/index.json").bufferedReader().use { JSONObject(it.readText()) }
    }
    fun find(language: String, spoken: String): VoiceClip? {
        val entry = index.optJSONArray(language + ":" + spoken.lowercase(Locale.ROOT)) ?: return null
        return VoiceClip("voice/" + entry.getInt(0) + ".vpack", entry.getLong(1), entry.getLong(2))
    }
}

internal fun spokenText(text: String, chinese: Boolean): String {
    val primary = if (chinese) text else text.substringBefore(';')
    return primary.substringBefore('(').substringBefore('（').trim()
}

/** All state transitions run on the main thread, including engine callbacks. */
class BilingualTtsHelper(context: Context, private val report: ((String, Boolean) -> Unit)? = null) {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val clips = VoiceLibrary(app)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private var player: MediaPlayer? = null
    private var engine: TextToSpeech? = null
    private var ready = false
    private var closed = false
    private var engineVersion = 0
    private var serial = 0L
    private var pending: Request? = null
    private var activeId: String? = null
    private var timeout: Runnable? = null

    private data class Request(val text: String, val chinese: Boolean, val slow: Boolean, val id: String) {
        val language get() = if (chinese) "zh" else "en"
        val label get() = if (chinese) "tiếng Trung" else "tiếng Anh"
    }

    fun speakEnglish(text: String, slow: Boolean = false) = play(text, false, slow)
    fun speakChinese(text: String, slow: Boolean = false) = play(text, true, slow)

    private fun notice(message: String) {
        if (closed) return
        if (report != null) report.invoke(message, true) else Toast.makeText(app, message, Toast.LENGTH_LONG).show()
    }

    private fun play(input: String, chinese: Boolean, slow: Boolean) {
        if (closed) return
        stop()
        val text = spokenText(input, chinese)
        if (text.isBlank()) return notice("Từ này chưa có nội dung để đọc.")
        if (app.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            return notice("Âm lượng đa phương tiện đang bằng 0. Tăng âm lượng rồi nhấn loa.")
        }
        val request = Request(text, chinese, slow, "word-" + (++serial))
        val clip = runCatching { clips.find(request.language, text) }.getOrNull()
        if (clip == null) useSpeech(request) else playClip(clip, request)
    }

    private fun playClip(clip: VoiceClip, request: Request) {
        val media = runCatching { MediaPlayer() }.getOrNull() ?: return useSpeech(request)
        player = media
        fun fallback() {
            if (media !== player) return
            releaseClip()
            useSpeech(request)
        }
        try {
            media.setAudioAttributes(attributes)
            media.setOnErrorListener { _, _, _ -> fallback(); true }
            media.setOnCompletionListener { if (it === player) releaseClip() }
            media.setOnPreparedListener {
                if (it === player && !closed) {
                    cancelTimeout()
                    try {
                        if (request.slow) it.playbackParams = PlaybackParams().setSpeed(.72f).setPitch(1f)
                        it.start()
                        report?.invoke("Đang phát ${request.label} từ bộ âm thanh ngoại tuyến.", false)
                    } catch (_: RuntimeException) { fallback() }
                }
            }
            app.assets.openFd(clip.file).use { fd ->
                require(clip.offset >= 0 && clip.length > 0 && clip.offset + clip.length <= fd.length)
                media.setDataSource(fd.fileDescriptor, fd.startOffset + clip.offset, clip.length)
            }
            onTimeout { fallback() }
            media.prepareAsync()
        } catch (_: Exception) { fallback() }
    }

    private fun onTimeout(action: () -> Unit) {
        cancelTimeout()
        timeout = Runnable(action).also { handler.postDelayed(it, 6000) }
    }

    private fun cancelTimeout() {
        timeout?.let { handler.removeCallbacks(it) }
        timeout = null
    }

    private fun releaseClip() {
        cancelTimeout()
        val old = player
        player = null
        old?.release()
    }

    private fun useSpeech(request: Request) {
        if (closed) return
        // While Android binds its TTS service keep the newest tap, including its language/speed.
        pending = request
        if (ready) return flushSpeech()
        report?.invoke("Đang khởi động bộ đọc Android…", false)
        onTimeout { engineFailed() }
        if (engine != null) return
        val version = ++engineVersion
        try {
            engine = TextToSpeech(app) { status ->
                handler.post {
                    if (closed || version != engineVersion) return@post
                    if (status != TextToSpeech.SUCCESS) return@post engineFailed()
                    ready = true
                    engine?.setAudioAttributes(attributes)
                    engine?.setOnUtteranceProgressListener(progress)
                    flushSpeech()
                }
            }
        } catch (_: RuntimeException) { engineFailed() }
    }

    private fun engineFailed() {
        val waiting = pending != null
        pending = null
        releaseEngine()
        if (waiting) {
            cancelTimeout()
            notice("Không mở được bộ đọc Android. Kiểm tra giọng đọc trong Cài đặt → Phát âm.")
        }
    }

    private fun flushSpeech() {
        val request = pending ?: return
        val tts = engine ?: return
        pending = null
        cancelTimeout()
        val locales = if (request.chinese) listOf(Locale.SIMPLIFIED_CHINESE, Locale.CHINESE)
            else listOf(Locale.US, Locale.UK, Locale.ENGLISH)
        try {
            if (locales.none { tts.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }) {
                notice("Thiếu giọng ${request.label}. Vào Cài đặt → Phát âm để chọn hoặc tải giọng.")
                return
            }
            tts.setSpeechRate(if (request.slow) .72f else .98f)
            activeId = request.id
            if (tts.speak(request.text, TextToSpeech.QUEUE_FLUSH, null, request.id) == TextToSpeech.ERROR) {
                speechError(request.id)
            } else {
                report?.invoke("Đã yêu cầu bộ đọc Android phát ${request.label}.", false)
                onTimeout { speechError(request.id) }
            }
        } catch (_: RuntimeException) {
            activeId = request.id
            speechError(request.id)
        }
    }

    private fun speechError(id: String?) {
        if (id == null || activeId != id || closed) return
        activeId = null
        cancelTimeout()
        releaseEngine()
        notice("Bộ đọc chưa phát được. Kiểm tra giọng và dữ liệu ngoại tuyến trong Cài đặt → Phát âm.")
    }

    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            handler.post { if (activeId != null && activeId == utteranceId) cancelTimeout() }
        }
        override fun onDone(utteranceId: String?) {
            handler.post {
                if (activeId != null && activeId == utteranceId) {
                    cancelTimeout()
                    activeId = null
                }
            }
        }
        @Deprecated("TTS also reports errors through this callback")
        override fun onError(utteranceId: String?) { handler.post { speechError(utteranceId) } }
        override fun onError(utteranceId: String?, errorCode: Int) { handler.post { speechError(utteranceId) } }
    }

    private fun releaseEngine() {
        engineVersion++
        ready = false
        engine?.shutdown()
        engine = null
    }

    fun stop() {
        pending = null
        activeId = null
        releaseClip()
        if (ready) engine?.stop()
    }

    fun shutdown() {
        closed = true
        stop()
        releaseEngine()
        handler.removeCallbacksAndMessages(null)
    }
}
