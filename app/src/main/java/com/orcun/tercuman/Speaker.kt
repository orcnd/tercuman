package com.orcun.tercuman

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.UUID

/** Offline text-to-speech for TR and AR through the phone's TTS engine (Google's if installed). */
class Speaker(context: Context, onReady: () -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val callbacks = HashMap<String, () -> Unit>()
    private var ready = false

    private val googleTts = "com.google.android.tts"
    private val hasGoogle = context.packageManager.getInstalledPackages(0).any { it.packageName == googleTts }

    val engineName get() = if (hasGoogle) "Google" else "varsayılan"

    private val tts: TextToSpeech = TextToSpeech(context, { status ->
        ready = status == TextToSpeech.SUCCESS
        main.post(onReady)
    }, if (hasGoogle) googleTts else null)

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) {}
            override fun onDone(id: String) = finish(id)
            @Deprecated("Deprecated in Java") override fun onError(id: String) = finish(id)
            override fun onError(id: String, errorCode: Int) = finish(id)
            override fun onStop(id: String, interrupted: Boolean) = finish(id)
        })
    }

    private fun finish(id: String) {
        val cb = synchronized(callbacks) { callbacks.remove(id) } ?: return
        main.post(cb)
    }

    /** Best installed offline voice for [lang], or null when the voice data is missing. */
    fun offlineVoice(lang: Lang): Voice? {
        if (!ready) return null
        val voices = runCatching { tts.voices }.getOrNull() ?: return null
        voices.filter { it.locale.language == lang.code }.forEach {
            android.util.Log.d("Tercuman", "voice ${it.name} ${it.locale} net=${it.isNetworkConnectionRequired} features=${it.features}")
        }
        return voices
            .filter { it.locale.language == lang.code && !it.isNetworkConnectionRequired }
            .filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .maxByOrNull { it.quality }
    }

    fun speak(text: String, lang: Lang, onDone: () -> Unit) {
        if (!ready) { onDone(); return }
        val voice = offlineVoice(lang)
        if (voice != null) tts.voice = voice else tts.language = lang.locale
        tts.setSpeechRate(0.95f)
        val id = UUID.randomUUID().toString()
        synchronized(callbacks) { callbacks[id] = onDone }
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) finish(id)
    }

    fun stop() = tts.stop()
    fun shutdown() = tts.shutdown()
}
