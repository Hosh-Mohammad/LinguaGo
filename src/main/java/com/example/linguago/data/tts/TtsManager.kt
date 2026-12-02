package com.example.linguago.data.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.linguago.model.Languages
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.Locale

/** Thin wrapper around Android's TextToSpeech that reports problems as readable messages. */
class TtsManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var failed = false
    private var pending: (() -> Unit)? = null

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun ensureEngine() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                pending?.invoke()
                pending = null
            } else {
                failed = true
                pending = null
                _messages.tryEmit("Text-to-speech isn't available on this device.")
            }
        }
    }

    fun speak(text: String, languageCode: String) {
        if (text.isBlank()) return
        if (failed) {
            _messages.tryEmit("Text-to-speech isn't available on this device.")
            return
        }
        ensureEngine()
        fun run() {
            val engine = tts ?: return
            when (engine.setLanguage(localeFor(languageCode))) {
                TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED ->
                    _messages.tryEmit(
                        "No ${Languages.nameOf(languageCode)} voice is installed. " +
                            "Install it in your phone's Text-to-speech settings."
                    )
                else -> engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "linguago")
            }
        }
        if (ready) run() else pending = { run() }
    }

    fun stop() {
        tts?.stop()
    }

    private fun localeFor(code: String): Locale = when (code) {
        "zh" -> Locale.SIMPLIFIED_CHINESE
        "no" -> Locale("nb", "NO")
        "tl" -> Locale("fil", "PH")
        "he" -> Locale("he", "IL")
        else -> Locale(code)
    }
}
