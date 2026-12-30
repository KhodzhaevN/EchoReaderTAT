package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** EchoReaderTAT: a word said by the phone's own voice: for those who read with their eyes and have brought no voice yet. */
internal object Speak {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var waits: Pair<String, Float>? = null

    /** [onSilent] — the phone has no voice for English. */
    fun say(c: Context, text: String, rate: Float = 0.9f, onSilent: () -> Unit = {}) {
        val t = tts
        if (t == null) { waits = text to rate; val app = c.applicationContext
            tts = TextToSpeech(app) { r -> if (r == TextToSpeech.SUCCESS) { ready = true; waits?.let { (s, k) -> waits = null; speak(s, k, onSilent) } } else { tts = null; onSilent() } }
        } else if (ready) speak(text, rate, onSilent) else waits = text to rate
    }
    private fun speak(text: String, rate: Float, onSilent: () -> Unit) { val t = tts ?: return
        val r = try { t.setLanguage(Locale.US) } catch (_: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { onSilent(); return }
        t.setSpeechRate(rate); t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word") }
    fun stop() { try { tts?.stop() } catch (_: Exception) { } }
}
