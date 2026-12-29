package com.orcun.tercuman

import android.content.res.AssetManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * The conversation pipeline: push-to-talk clips and typed text go through one queue, in order:
 * noise filter → recognise (Whisper/Moonshine) → translate (engine chain) → speak. Pressing the talk button
 * stops any speech in progress, so the phone never hears itself.
 * All [Ui] calls happen on [scope]'s thread (the main thread).
 */
class Conversation(
    private val scope: CoroutineScope,
    private val assets: AssetManager,
    private val models: ModelStore,
    val translation: TranslationChain,
    private val voice: VoiceOutput,
    private val ui: Ui,
    /** Debug builds: each clip is written here as a WAV, raw and filtered (last [DUMP_KEEP] kept). */
    private val utteranceDumpDir: java.io.File? = null,
) {
    interface Ui {
        fun status(text: String)
        fun show(lang: Lang, text: String, kind: Kind)
        fun partnerChanged(lang: Lang)
        /** Mic loudness 0..1 while a talk button is held. */
        fun level(value: Float) {}
        /** A warning when the phone would speak too quietly to be heard, else null. */
        fun volumeWarning(): String? = null
        /** A warning when the phone is short of memory for the models, else null. */
        fun memoryWarning(): String? = null
    }

    enum class Kind { HEARD, TYPED, TRANSLATED, PRICE }

    private sealed interface Job
    private class Audio(val samples: FloatArray, val side: Side = Side.ANY) : Job
    private class Typed(val text: String, val lang: Lang) : Job
    private class Phrase(val phrase: Phrasebook.Phrase) : Job
    /** The other person tapped a quick answer or typed a price: [shown] on their half, [said] to the owner. */
    private class Partner(val shown: String, val said: String) : Job

    private val jobs = Channel<Job>(capacity = 8)
    private val asrExecutor = Executors.newSingleThreadExecutor()
    private val asrThread = asrExecutor.asCoroutineDispatcher()
    private var asr: Asr? = null
    private var clean: CleanAudio? = null
    /** Side of the latest press, for the status text only; each clip carries its own side. */
    private var side = Side.ANY
    private val ptt = PushToTalk(
        onClip = { samples, s -> jobs.trySend(Audio(samples, s)) },
        onLevel = { v -> scope.launch { ui.level(v) } },
    )
    private val lastTranslation = HashMap<Lang, String>()

    /** null = detect the language automatically. */
    var forced: Lang? = null

    /** The other person's language, shown on the bottom half: Arabic or English. */
    var partner = Lang.AR
        set(value) { field = value; ui.partnerChanged(value) }

    val isTalking get() = ptt.isRecording

    /** Lira per dirham for the price line, or null until the owner sets it (💱). */
    var aedToTry: Double? = null

    /** When the rate was typed (ms), for the "rate is old" reminder; 0 = unknown. */
    var rateSavedAt = 0L

    /** Fixed noise filter mix 0..1 for tests (debug builds only), or null = adaptive per clip. */
    var denoiseMix: Float? = null
        set(value) { field = value; clean?.mix = value }

    fun start() { scope.launch { for (job in jobs) process(job) } }

    fun submitText(text: String, lang: Lang) { jobs.trySend(Typed(text, lang)) }

    /** Queues audio as if it came from the microphone (debug hook). */
    suspend fun submitAudio(samples: FloatArray, side: Side = Side.ANY) {
        ensureAsr()
        jobs.send(Audio(samples, side))
    }

    private suspend fun ensureAsr(): Asr {
        asr?.let { return it }
        val t0 = System.currentTimeMillis()
        return withContext(asrThread) {
            asr ?: Asr(models).also {
                asr = it
                clean = CleanAudio(assets).also { c -> c.mix = denoiseMix }
            }
        }.also { Log.i(TAG, "asr ready in ${System.currentTimeMillis() - t0} ms") }
    }

    /** Loads the recogniser in the background so the first clip is not slowed down by it. */
    fun preload() {
        if (asr != null || !models.isReady()) return
        scope.launch { runCatching { ensureAsr() }.onFailure { Log.e(TAG, "asr preload failed", it) } }
    }

    /** A talk button pressed: any speech stops and the microphone opens. [s] says whose button it was. */
    fun startTalking(s: Side) {
        side = s
        voice.stop()
        ptt.press(s)
        ui.status(talkingText())
    }

    /** Talk button released: the clip (plus a short tail) goes to recognition. */
    fun stopTalking() = ptt.release()

    private fun talkingText() = when (val f = LangRouting.forcedFor(side, forced)) {
        null -> if (side == Side.PARTNER) "🔴 Dinliyor (Arapça / İngilizce)… Bırakınca çevrilir."
            else "🔴 Dinliyor… Bırakınca çevrilir."
        else -> "🔴 Dinliyor (${f.trName})… Bırakınca çevrilir."
    }

    private fun idleText() = if (isTalking) talkingText() else READY_TEXT

    /** A phrasebook entry: shown on both halves and spoken in the partner's language, no recognition or translation. */
    fun sayPhrase(p: Phrasebook.Phrase) { jobs.trySend(Phrase(p)) }

    /** A one-tap answer from the other person. */
    fun partnerReply(r: QuickReplies.Reply) { jobs.trySend(Partner(r.label(partner), r.tr)) }

    /** A price typed by the other person on the 🔢 pad. */
    fun partnerPrice(amount: Double) {
        jobs.trySend(Partner(QuickReplies.priceForPartner(amount, partner), QuickReplies.priceForOwner(amount)))
    }

    /** A translation restored from the saved history, so 🔊 works after a restart. */
    fun remember(lang: Lang, text: String) { lastTranslation[lang] = text }

    /**
     * Offline self-test (#6): each [SelfTest.cases] sentence is spoken by the neural voice into memory, heard back
     * through the noise filter and Whisper with automatic language detection, and translated.
     */
    suspend fun selfTest(progress: (String) -> Unit): List<SelfTest.Result> {
        val out = ArrayList<SelfTest.Result>()
        for (c in SelfTest.cases) {
            progress("🧪 ${c.lang.trName} sınanıyor… (${out.size + 1}/${SelfTest.cases.size})")
            out += runCatching {
                val engine = ensureAsr()
                val cleaner = clean!!
                val t0 = System.currentTimeMillis()
                val (audio, rate) = voice.synthesize(c.text, c.lang) ?: error("ses üretilemedi (model yok ya da 30 sn aşıldı)")
                val voiceMs = System.currentTimeMillis() - t0
                val pad = FloatArray(Clip.SAMPLE_RATE * 3 / 10)
                val pcm = pad + SelfTest.resample(audio, rate, Clip.SAMPLE_RATE) + pad
                val hint = if (c.lang == Lang.TR) partner else c.lang
                val t1 = System.currentTimeMillis()
                val heard = withContext(asrThread) { engine.transcribe(cleaner.prepare(pcm).samples, null, hint) }
                val asrMs = System.currentTimeMillis() - t1
                val to = if (heard.lang == Lang.TR) Lang.AR else Lang.TR
                val t2 = System.currentTimeMillis()
                val tr = translation.translate(heard.text, heard.lang, to, useCache = false)
                SelfTest.Result(c, heard.text, heard.lang, tr.text, voiceMs, asrMs, System.currentTimeMillis() - t2)
            }.getOrElse {
                if (it is kotlinx.coroutines.CancellationException) throw it
                SelfTest.Result(c, "", null, "", 0, 0, 0, error = it.message ?: it.javaClass.simpleName)
            }
            Log.i(TAG, "selftest ${c.lang.code} ok=${out.last().ok} heard=${out.last().heard} translated=${out.last().translated}")
        }
        return out
    }

    /** Forgets the last translations (the 🗑 button); the screen is cleared by the caller. */
    fun clearHistory() = lastTranslation.clear()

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
        val started = System.currentTimeMillis()
        var asrMs: Long? = null
        var clipMs: Long? = null
        if (job is Partner) {
            ui.show(partner, job.shown, Kind.TYPED)
            ui.show(Lang.TR, job.said, Kind.TRANSLATED)
            lastTranslation[Lang.TR] = job.said
            Numbers.priceLine(Numbers.prices(job.said), aedToTry)?.let { ui.show(Lang.TR, it, Kind.PRICE) }
            speak(job.said, Lang.TR)
            ui.status(idleText())
            return
        }
        if (job is Phrase) {
            val to = partner
            val text = job.phrase.text(to)
            ui.show(Lang.TR, job.phrase.tr, Kind.TYPED)
            ui.show(to, text, Kind.TRANSLATED)
            lastTranslation[to] = text
            speak(text, to)
            ui.status(idleText())
            return
        }
        val (text, from) = when (job) {
            is Phrase, is Partner -> return
            is Typed -> job.text to job.lang
            is Audio -> {
                if (Clip.tooShort(job.samples)) { ui.status(HOLD_TEXT); return }
                ui.status("✍️ Yazıya dökülüyor…")
                val heard = try {
                    val engine = ensureAsr()
                    val cleaner = clean!!
                    val p = partner
                    withContext(asrThread) {
                        val c = cleaner.prepare(job.samples)
                        Log.i(TAG, "clip ${job.samples.size * 1000L / Clip.SAMPLE_RATE} ms, filter ${c.filterMs} ms " +
                            "mix ${c.mix} (snr ${"%.1f".format(java.util.Locale.ROOT, c.snrDb)} dB), speech ${c.hasSpeech}")
                        dump(job.samples, c.samples, c.mix)
                        val f = LangRouting.forcedFor(job.side, forced)
                        if (c.hasSpeech) engine.transcribe(c.samples, f, p, job.side == Side.PARTNER) else null
                    }
                } catch (e: Throwable) {
                    ui.status("Tanıma hatası: ${e.message}"); return
                }
                if (heard == null) { ui.status("Ses algılanmadı. $HOLD_TEXT"); return }
                Log.i(TAG, "heard ${heard.lang} in ${heard.millis} ms: ${heard.text}")
                asrMs = heard.millis
                clipMs = job.samples.size * 1000L / Clip.SAMPLE_RATE
                if (LangRouting.isJunk(heard.text)) { ui.status(idleText()); return }
                val fixed = Glossary.fix(Repeats.clean(heard.text), heard.lang)
                if (fixed != heard.text) Log.i(TAG, "glossary: ${heard.text} -> $fixed")
                fixed to heard.lang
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
        Log.i(TAG, "translation engine=${out.engine} ms=${out.millis} fallback=${out.fellBack} cached=${out.cached}")
        ui.show(to, out.text, Kind.TRANSLATED)
        Numbers.priceLine((Numbers.prices(text) + Numbers.prices(out.text)).distinct(), aedToTry)?.let {
            Log.i(TAG, "price $it")
            val note = if (aedToTry != null) Numbers.rateNote(rateSavedAt, System.currentTimeMillis()) else null
            ui.show(Lang.TR, if (note != null) "$it\n$note" else it, Kind.PRICE)
        }
        lastTranslation[to] = out.text
        val timing = Timing.line(asrMs, out.millis, System.currentTimeMillis() - started)
        Log.i(TAG, "timing $timing")
        val slow = asrMs != null && clipMs != null && Health.slow(clipMs, asrMs)
        if (slow) Log.w(TAG, "slow recognition: $asrMs ms for a $clipMs ms clip, ${ui.memoryWarning() ?: "memory ok"}")
        speak(out.text, to)
        ui.status(idleText() + "\n" + timing + if (slow) "\n" + (ui.memoryWarning() ?: Health.SLOW_TEXT) else "")
    }

    /** Speaks and waits until done or until the talk button is pressed. */
    private suspend fun speak(text: String, lang: Lang) {
        if (isTalking) return // the user is already talking again; 🔊 replays it later
        ui.status("🔊 Okunuyor…" + (ui.volumeWarning()?.let { "\n$it" } ?: ""))
        voice.speak(text, lang)
    }

    /** Debug builds: keeps the raw and the filtered clip side by side, to judge the noise filter on real audio. */
    private fun dump(raw: FloatArray, cleaned: FloatArray, mix: Float) {
        val dir = utteranceDumpDir ?: return
        runCatching {
            dir.mkdirs()
            val t = System.currentTimeMillis()
            java.io.File(dir, "u-$t-raw.wav").writeBytes(Wav.encodePcm16(raw, Clip.SAMPLE_RATE))
            java.io.File(dir, "u-$t-mix${(mix * 100).toInt()}.wav").writeBytes(Wav.encodePcm16(cleaned, Clip.SAMPLE_RATE))
            dir.listFiles()?.sortedBy { it.name }?.dropLast(DUMP_KEEP * 2)?.forEach { it.delete() }
        }.onFailure { Log.w(TAG, "clip dump failed", it) }
    }

    fun release() {
        ptt.release()
        translation.close()
        val engine = asr
        val cleaner = clean
        asrExecutor.execute { engine?.release(); cleaner?.release() }
        asrExecutor.shutdown()
    }

    companion object {
        const val READY_TEXT = "Hazır. Konuşan kişinin tuşuna basılı tutun, bitince bırakın."
        const val HOLD_TEXT = "Tuşa basılı tutarken konuşun, bitince bırakın."
        private const val DUMP_KEEP = 30
        private const val TAG = "Tercuman"
    }
}
