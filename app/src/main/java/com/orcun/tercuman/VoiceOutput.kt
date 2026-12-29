package com.orcun.tercuman

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/** Reads translations aloud: Supertonic neural voice first, Google/system TTS as fallback, each with a time limit. */
class VoiceOutput(private val models: ModelStore, private val speaker: Speaker) {

    enum class Mode(val label: String) { FEMALE("🔈 Kadın"), MALE("🔈 Erkek"), GOOGLE("🔈 Google") }

    var mode = Mode.FEMALE

    private val executor = Executors.newSingleThreadExecutor()
    private val thread = executor.asCoroutineDispatcher()
    private var neural: NeuralVoice? = null

    /** Bumped by [stop]; a speak call started before the bump never plays. */
    @Volatile private var epoch = 0

    /** Speaks [text] and returns when done or when the time limit is hit. Never throws. */
    suspend fun speak(text: String, lang: Lang) {
        // A stuck engine must not block the conversation: give up after a generous, length-based limit.
        val limit = 15_000L + 250L * text.length
        val my = epoch
        val timedOut = java.util.concurrent.atomic.AtomicBoolean(false)
        val cancelled = { epoch != my || timedOut.get() }
        var done = false
        if (mode != Mode.GOOGLE && models.isReady()) {
            val sid = if (mode == Mode.MALE) NeuralVoice.MALE else NeuralVoice.FEMALE
            done = withTimeoutOrNull(limit) {
                runCatching {
                    withContext(thread) { (neural ?: NeuralVoice(models).also { neural = it }).speak(text, lang, sid, cancelled = cancelled) }
                }.onFailure { Log.e(TAG, "neural tts failed, using Google", it) }.isSuccess
            } ?: run { timedOut.set(true); Log.w(TAG, "neural TTS timed out after $limit ms"); true }
        }
        if (!done && !cancelled()) {
            val finished = withTimeoutOrNull(limit) {
                suspendCancellableCoroutine { cont -> speaker.speak(text, lang) { if (cont.isActive) cont.resume(Unit) } }
            }
            if (finished == null) { speaker.stop(); Log.w(TAG, "TTS timed out after $limit ms") }
        }
    }

    /** Neural voice samples and their rate for [text], or null when the models are missing or it takes too long. */
    suspend fun synthesize(text: String, lang: Lang): Pair<FloatArray, Int>? {
        if (!models.isReady()) return null
        return withTimeoutOrNull(30_000) {
            withContext(thread) { (neural ?: NeuralVoice(models).also { neural = it }).generate(text, lang, NeuralVoice.FEMALE) }
        }
    }

    /** Cuts off whatever is being read; [speak] then returns at once. */
    fun stop() {
        epoch++
        neural?.stop()
        speaker.stop()
    }

    /** Loads the neural voice in the background so the first translation is read without delay. */
    fun warmUp(scope: CoroutineScope) {
        if (mode == Mode.GOOGLE || !models.isReady() || neural != null) return
        scope.launch {
            runCatching {
                withContext(thread) { if (neural == null) NeuralVoice(models).also { it.warmUp(); neural = it } }
            }.onFailure { Log.e(TAG, "neural warm-up failed", it) }
        }
    }

    fun release() {
        neural?.stop()
        val voice = neural
        executor.execute { voice?.release() }
        executor.shutdown()
        speaker.shutdown()
    }

    private companion object { const val TAG = "Tercuman" }
}
