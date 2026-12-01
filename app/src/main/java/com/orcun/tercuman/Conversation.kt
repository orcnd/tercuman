package com.orcun.tercuman

import android.content.res.AssetManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * The conversation pipeline: utterances and typed text go through one queue, in order:
 * recognise (Whisper/Moonshine) → translate (engine chain) → speak, with the microphone muted while speaking.
 * All [Ui] calls happen on [scope]'s thread (the main thread).
 */
class Conversation(
    private val scope: CoroutineScope,
    private val assets: AssetManager,
    private val models: ModelStore,
    val translation: TranslationChain,
    private val voice: VoiceOutput,
    private val ui: Ui,
    /** Debug builds: where the listener writes each utterance as a WAV (issue #24 diagnostics). */
    private val utteranceDumpDir: java.io.File? = null,
) {
    interface Ui {
        fun status(text: String)
        fun show(lang: Lang, text: String, kind: Kind)
        fun partnerChanged(lang: Lang)
    }

    enum class Kind { HEARD, TYPED, TRANSLATED }

    private sealed interface Job
    private class Audio(val samples: FloatArray) : Job
    private class Typed(val text: String, val lang: Lang) : Job

    private val jobs = Channel<Job>(capacity = 8)
    private val asrExecutor = Executors.newSingleThreadExecutor()
    private val asrThread = asrExecutor.asCoroutineDispatcher()
    private var asr: Asr? = null
    private var listener: Listener? = null
    private val lastTranslation = HashMap<Lang, String>()

    /** null = detect the language automatically. */
    var forced: Lang? = null

    /** The other person's language, shown on the bottom half: Arabic or English. */
    var partner = Lang.AR
        set(value) { field = value; ui.partnerChanged(value) }

    val isListening get() = listener?.isRunning == true

    fun start() { scope.launch { for (job in jobs) process(job) } }

    fun submitText(text: String, lang: Lang) { jobs.trySend(Typed(text, lang)) }

    /** Queues audio as if it came from the microphone (debug hook). */
    suspend fun submitAudio(samples: FloatArray) {
        ensureAsr()
        jobs.send(Audio(samples))
    }

    private suspend fun ensureAsr(): Asr {
        asr?.let { return it }
        val t0 = System.currentTimeMillis()
        return withContext(asrThread) { Asr(models) }.also {
            asr = it
            Log.i(TAG, "asr ready in ${System.currentTimeMillis() - t0} ms")
        }
    }

    /** Loads the recogniser if needed and starts the microphone. Throws if a model cannot be opened. */
    suspend fun startListening() {
        ensureAsr()
        val l = listener ?: Listener(
            assets,
            onUtterance = { samples -> jobs.trySend(Audio(samples)) },
            onSpeaking = { on -> if (on) scope.launch { ui.status("🗣 Konuşma algılandı…") } },
            dumpDir = utteranceDumpDir,
        ).also { listener = it }
        l.start()
    }

    fun stopListening() { listener?.stop() }

    fun listeningText() = when (val f = forced) {
        null -> "Dinliyor… Türkçe, Arapça ya da İngilizce konuşun."
        else -> "Dinliyor… (sadece ${f.trName})"
    }

    private fun idleText() = if (isListening) listeningText() else "Hazır."

    fun replay(lang: Lang) {
        val text = lastTranslation[lang] ?: return
        scope.launch { speak(text, lang); ui.status(idleText()) }
    }

    /** The most recent translation, preferring the partner's side (used when the voice changes). */
    fun lastSpokenLang(): Lang? = when {
        lastTranslation[partner] != null -> partner
        lastTranslation[Lang.TR] != null -> Lang.TR
        else -> null
    }

    private suspend fun process(job: Job) {
        val (text, from) = when (job) {
            is Typed -> job.text to job.lang
            is Audio -> {
                val engine = asr ?: return
                ui.status("✍️ Yazıya dökülüyor…")
                val heard = try {
                    val p = partner
                    withContext(asrThread) { engine.transcribe(job.samples, forced, p) }
                } catch (e: Throwable) {
                    ui.status("Tanıma hatası: ${e.message}"); return
                }
                Log.i(TAG, "heard ${heard.lang} in ${heard.millis} ms: ${heard.text}")
                if (LangRouting.isJunk(heard.text)) { ui.status(idleText()); return }
                heard.text to heard.lang
            }
        }
        if (from != Lang.TR && from != partner) partner = from
        val to = if (from == Lang.TR) partner else Lang.TR
        ui.show(from, text, if (job is Typed) Kind.TYPED else Kind.HEARD)
        ui.status("🔁 Çevriliyor…")
        val out = try {
            translation.translate(text, from, to)
        } catch (e: Exception) {
            ui.status("Çeviri hatası: ${e.message}"); return
        }
        // tools/phone_test.sh and tools/eval/run_eval.sh parse the "translated" line: keep its format.
        Log.i(TAG, "translated ${from}->${to}: ${out.text}")
        Log.i(TAG, "translation engine=${out.engine} ms=${out.millis} fallback=${out.fellBack}")
        ui.show(to, out.text, Kind.TRANSLATED)
        lastTranslation[to] = out.text
        speak(out.text, to)
        ui.status(idleText())
    }

    /** Speaks and waits until done; the microphone is muted meanwhile so the app does not hear itself. */
    private suspend fun speak(text: String, lang: Lang) {
        ui.status("🔊 Okunuyor…")
        listener?.muted = true
        try {
            voice.speak(text, lang)
            delay(250) // let the speaker's tail fade before listening again
        } finally {
            listener?.muted = false
        }
    }

    fun release() {
        listener?.stop()
        listener?.release()
        translation.close()
        val engine = asr
        asrExecutor.execute { engine?.release() }
        asrExecutor.shutdown()
    }

    private companion object { const val TAG = "Tercuman" }
}
