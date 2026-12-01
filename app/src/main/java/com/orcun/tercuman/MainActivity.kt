package com.orcun.tercuman

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.SpannableStringBuilder
import android.util.Log
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.coroutines.resume

class MainActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val asrExecutor = Executors.newSingleThreadExecutor()
    private val asrThread = asrExecutor.asCoroutineDispatcher()
    private val ttsExecutor = Executors.newSingleThreadExecutor()
    private val ttsThread = ttsExecutor.asCoroutineDispatcher()
    private var neural: NeuralVoice? = null

    /** Which voice reads translations aloud. */
    private enum class VoiceMode(val label: String) { FEMALE("🔈 Kadın"), MALE("🔈 Erkek"), GOOGLE("🔈 Google") }
    private var voiceMode = VoiceMode.FEMALE

    private lateinit var models: ModelStore
    private lateinit var translator: Translator
    private lateinit var speaker: Speaker
    private var asr: Asr? = null
    private var listener: Listener? = null

    /** Work items processed one at a time, in order. */
    private sealed interface Job
    private class Audio(val samples: FloatArray) : Job
    private class Typed(val text: String, val lang: Lang) : Job
    private val jobs = Channel<Job>(capacity = 8)

    private var forced: Lang? = null // null = detect automatically
    /** The other person's language, shown on the bottom half: Arabic or English. */
    private var partner = Lang.AR
    private var settingUp = false
    private val lastTranslation = HashMap<Lang, String>()

    private lateinit var status: TextView
    private lateinit var mic: Button
    private lateinit var setup: Button
    private lateinit var trLog: TextView
    private lateinit var partnerLog: TextView
    private lateinit var trScroll: ScrollView
    private lateinit var partnerScroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        models = ModelStore(filesDir)
        translator = Translator()
        speaker = Speaker(this) { refreshReadiness() }

        status = findViewById(R.id.status)
        mic = findViewById(R.id.mic)
        setup = findViewById(R.id.setup)
        trLog = findViewById(R.id.trLog)
        partnerLog = findViewById(R.id.arLog)
        trScroll = findViewById(R.id.trScroll)
        partnerScroll = findViewById(R.id.arScroll)

        mic.setOnClickListener { toggleListening() }
        setup.setOnClickListener { runSetup() }
        findViewById<Button>(R.id.mode).setOnClickListener { cycleMode(it as Button) }
        voiceMode = runCatching { VoiceMode.valueOf(prefs().getString("voice", null)!!) }.getOrDefault(VoiceMode.FEMALE)
        findViewById<Button>(R.id.voice).apply {
            text = voiceMode.label
            setOnClickListener {
                voiceMode = VoiceMode.entries[(voiceMode.ordinal + 1) % VoiceMode.entries.size]
                text = voiceMode.label
                prefs().edit().putString("voice", voiceMode.name).apply()
                refreshReadiness()
                (lastTranslation[partner] ?: lastTranslation[Lang.TR])?.let { replay(if (lastTranslation[partner] != null) partner else Lang.TR) }
            }
        }
        findViewById<Button>(R.id.flip).setOnClickListener {
            val half = findViewById<View>(R.id.trHalf)
            half.rotation = if (half.rotation == 0f) 180f else 0f
        }
        findViewById<Button>(R.id.trReplay).setOnClickListener { replay(Lang.TR) }
        findViewById<Button>(R.id.arReplay).setOnClickListener { replay(partner) }
        findViewById<TextView>(R.id.partnerLabel).setOnClickListener {
            setPartner(if (partner == Lang.AR) Lang.EN else Lang.AR)
        }
        wireInput(R.id.trInput, R.id.trSend) { Lang.TR }
        wireInput(R.id.arInput, R.id.arSend) { partner }
        setPartner(Lang.AR)

        scope.launch { for (job in jobs) process(job) }
        refreshReadiness()
        warmUpVoice()
        debugHook(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        debugHook(intent)
    }

    /**
     * Debug builds only: lets an emulator test feed a 16 kHz mono WAV as if it came from the
     * microphone (`adb shell am start -n … --es wav /sdcard/x.wav`), or run setup (`--ez setup true`).
     */
    private fun debugHook(i: Intent?) {
        if (!BuildConfig.DEBUG || i == null) return
        if (i.getBooleanExtra("setup", false)) runSetup()
        i.getStringExtra("text")?.let { t ->
            val l = Lang.entries.firstOrNull { it.code == i.getStringExtra("lang") } ?: Lang.TR
            jobs.trySend(Typed(t, l))
        }
        val path = i.getStringExtra("wav") ?: return
        scope.launch {
            Log.i(TAG, "debug wav $path")
            val t0 = System.currentTimeMillis()
            if (asr == null) asr = withContext(asrThread) { Asr(models) }
            Log.i(TAG, "asr ready in ${System.currentTimeMillis() - t0} ms")
            val samples = withContext(Dispatchers.IO) { readWav16k(java.io.File(path)) }
            Log.i(TAG, "queued ${samples.size} samples")
            jobs.send(Audio(samples))
        }
    }

    private fun readWav16k(f: java.io.File): FloatArray {
        val bytes = f.readBytes()
        // Find the "data" chunk.
        var p = 12
        while (p + 8 <= bytes.size) {
            val id = String(bytes, p, 4, Charsets.US_ASCII)
            val len = java.nio.ByteBuffer.wrap(bytes, p + 4, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int
            if (id == "data") {
                val buf = java.nio.ByteBuffer.wrap(bytes, p + 8, minOf(len, bytes.size - p - 8)).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                return FloatArray(buf.remaining() / 2) { buf.short / 32768f }
            }
            p += 8 + len
        }
        error("WAV data chunk yok")
    }

    // ---------- readiness / setup ----------

    private data class Missing(val whisper: Boolean, val translate: Boolean, val voices: List<Lang>)

    private suspend fun missing(): Missing {
        val tr = runCatching { translator.isReady() }.getOrDefault(false)
        // Google voices only matter when the Google voice is chosen; the neural voice is part of the models.
        val voices = if (voiceMode == VoiceMode.GOOGLE) Lang.entries.filter { speaker.offlineVoice(it) == null } else emptyList()
        return Missing(!models.isReady(), !tr, voices)
    }

    private fun refreshReadiness() {
        scope.launch {
            if (settingUp) return@launch
            val m = missing()
            if (settingUp) return@launch
            val parts = buildList {
                if (m.whisper) add("konuşma ve ses modelleri (~660 MB)")
                if (m.translate) add("çeviri paketleri (~90 MB)")
                if (m.voices.isNotEmpty()) add("ses paketi: " + m.voices.joinToString { it.trName })
            }
            if (parts.isEmpty()) {
                setup.visibility = View.GONE
                if (listener?.isRunning != true) setStatus("Hazır. Offline çalışır. 🎤 Dinle'ye bas.")
            } else {
                setup.visibility = View.VISIBLE
                setStatus("Eksik: " + parts.joinToString(", "))
            }
        }
    }

    private fun runSetup() {
        if (settingUp) return
        settingUp = true
        setup.isEnabled = false
        scope.launch {
            try {
                if (!models.isReady()) {
                    withContext(Dispatchers.IO) {
                        models.download { pct -> runOnUiThread { setStatus("Konuşma ve ses modelleri indiriliyor… %$pct") } }
                    }
                }
                if (!translator.isReady()) {
                    setStatus("Çeviri paketleri indiriliyor…")
                    translator.download()
                }
                val voices = if (voiceMode == VoiceMode.GOOGLE) Lang.entries.filter { speaker.offlineVoice(it) == null } else emptyList()
                if (voices.isNotEmpty()) {
                    setStatus("Ses ayarlarında şu sesleri indir, sonra geri dön: " + voices.joinToString { it.trName })
                    openTtsVoiceInstall()
                }
            } catch (e: Exception) {
                Log.e(TAG, "setup failed", e)
                setStatus("Hazırlık hatası: ${e.message}")
                settingUp = false
                setup.isEnabled = true
                return@launch
            }
            settingUp = false
            setup.isEnabled = true
            refreshReadiness()
            warmUpVoice()
        }
    }

    private fun openTtsVoiceInstall() {
        val intents = listOf(
            Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage("com.google.android.tts"),
            Intent("com.android.settings.TTS_SETTINGS"),
        )
        for (i in intents) {
            if (runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    override fun onResume() {
        super.onResume()
        refreshReadiness()
    }

    // ---------- listening ----------

    private fun toggleListening() {
        listener?.let {
            if (it.isRunning) { it.stop(); mic.text = "🎤 Dinle"; setStatus("Durduruldu."); return }
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        if (!models.isReady()) { setStatus("Önce 'Hazırla' ile konuşma modellerini indir."); return }
        mic.isEnabled = false
        setStatus("Model yükleniyor…")
        scope.launch {
            try {
                if (asr == null) asr = withContext(asrThread) { Asr(models) }
                val l = listener ?: Listener(
                    assets,
                    onUtterance = { samples -> jobs.trySend(Audio(samples)) },
                    onSpeaking = { on -> runOnUiThread { if (on) setStatus("🗣 Konuşma algılandı…") } },
                ).also { listener = it }
                l.start()
                mic.text = "⏹ Durdur"
                setStatus(listeningText())
            } catch (e: Throwable) {
                setStatus("Model açılamadı: ${e.message}")
            } finally {
                mic.isEnabled = true
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) toggleListening()
        else if (requestCode == REQ_MIC) setStatus("Mikrofon izni olmadan sadece yazılı çeviri çalışır.")
    }

    private fun listeningText() = when (val f = forced) {
        null -> "Dinliyor… Türkçe, Arapça ya da İngilizce konuşun."
        else -> "Dinliyor… (sadece ${f.trName})"
    }

    private fun cycleMode(b: Button) {
        forced = when (forced) { null -> Lang.TR; Lang.TR -> Lang.AR; Lang.AR -> Lang.EN; Lang.EN -> null }
        forced?.let { if (it != Lang.TR) setPartner(it) }
        b.text = "Dil: " + (forced?.code?.uppercase() ?: "Oto")
        if (listener?.isRunning == true) setStatus(listeningText())
    }

    /** Switches the bottom half between Arabic (right-to-left) and English. */
    private fun setPartner(l: Lang) {
        partner = l
        val half = findViewById<View>(R.id.arHalf)
        half.layoutDirection = if (l.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        findViewById<TextView>(R.id.partnerLabel).text = if (l == Lang.AR) "العربية  ⇄ EN" else "ENGLISH  ⇄ عربي"
        findViewById<Button>(R.id.arReplay).text = if (l == Lang.AR) "🔊 إعادة" else "🔊 Repeat"
        findViewById<Button>(R.id.arSend).text = if (l == Lang.AR) "ترجم" else "Translate"
        findViewById<EditText>(R.id.arInput).apply {
            hint = if (l == Lang.AR) "اكتب بالعربية…" else "Type in English…"
            textDirection = if (l.rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        }
    }

    // ---------- pipeline ----------

    private suspend fun process(job: Job) {
        val (text, from) = when (job) {
            is Typed -> job.text to job.lang
            is Audio -> {
                val engine = asr ?: return
                setStatus("✍️ Yazıya dökülüyor…")
                val heard = try {
                    val p = partner
                    withContext(asrThread) { engine.transcribe(job.samples, forced, p) }
                } catch (e: Throwable) {
                    setStatus("Tanıma hatası: ${e.message}"); return
                }
                Log.i(TAG, "heard ${heard.lang} in ${heard.millis} ms: ${heard.text}")
                if (LangRouting.isJunk(heard.text)) { setStatus(listeningText()); return }
                heard.text to heard.lang
            }
        }
        if (from != Lang.TR && from != partner) setPartner(from)
        val to = if (from == Lang.TR) partner else Lang.TR
        append(from, text, if (job is Typed) Kind.TYPED else Kind.HEARD)
        setStatus("🔁 Çevriliyor…")
        val out = try {
            translator.translate(text, from, to)
        } catch (e: Exception) {
            setStatus("Çeviri hatası: ${e.message}"); return
        }
        Log.i(TAG, "translated ${from}->${to}: $out")
        append(to, out, Kind.TRANSLATED)
        lastTranslation[to] = out
        speak(out, to)
        setStatus(if (listener?.isRunning == true) listeningText() else "Hazır.")
    }

    /** Speaks and waits until done; the microphone is muted meanwhile so the app does not hear itself. */
    private suspend fun speak(text: String, lang: Lang) {
        setStatus("🔊 Okunuyor…")
        listener?.muted = true
        // A stuck engine must not block the queue: give up after a generous, length-based limit.
        val limit = 15_000L + 250L * text.length
        var done = false
        if (voiceMode != VoiceMode.GOOGLE && models.isReady()) {
            val sid = if (voiceMode == VoiceMode.MALE) NeuralVoice.MALE else NeuralVoice.FEMALE
            done = kotlinx.coroutines.withTimeoutOrNull(limit) {
                runCatching {
                    withContext(ttsThread) {
                        val v = neural ?: NeuralVoice(models).also { neural = it }
                        v.speak(text, lang, sid)
                    }
                }.onFailure { Log.e(TAG, "neural tts failed, using Google", it) }.isSuccess
            } ?: run { neural?.stop(); Log.w(TAG, "neural TTS timed out after $limit ms"); true }
        }
        if (!done) {
            val finished = kotlinx.coroutines.withTimeoutOrNull(limit) {
                suspendCancellableCoroutine { cont -> speaker.speak(text, lang) { if (cont.isActive) cont.resume(Unit) } }
            }
            if (finished == null) { speaker.stop(); Log.w(TAG, "TTS timed out after $limit ms") }
        }
        kotlinx.coroutines.delay(250) // let the speaker's tail fade before listening again
        listener?.muted = false
    }

    private fun prefs() = getSharedPreferences("tercuman", MODE_PRIVATE)

    /** Loads the neural voice in the background so the first translation is read without delay. */
    private fun warmUpVoice() {
        if (voiceMode == VoiceMode.GOOGLE || !models.isReady() || neural != null) return
        scope.launch {
            runCatching {
                withContext(ttsThread) {
                    if (neural == null) NeuralVoice(models).also { it.warmUp(); neural = it }
                }
            }.onFailure { Log.e(TAG, "neural warm-up failed", it) }
        }
    }

    private fun replay(lang: Lang) {
        val text = lastTranslation[lang] ?: return
        scope.launch { speak(text, lang); setStatus(if (listener?.isRunning == true) listeningText() else "Hazır.") }
    }

    private fun wireInput(inputId: Int, sendId: Int, lang: () -> Lang) {
        val input = findViewById<EditText>(inputId)
        val send = {
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) { jobs.trySend(Typed(t, lang())); input.text.clear() }
        }
        findViewById<Button>(sendId).setOnClickListener { send() }
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEND) { send(); true } else false
        }
    }

    // ---------- UI helpers ----------

    private enum class Kind { HEARD, TYPED, TRANSLATED }

    private fun label(lang: Lang, kind: Kind): String = when (lang) {
        Lang.TR -> when (kind) { Kind.HEARD -> "🎤 duyulan  "; Kind.TYPED -> "✍️ yazılan  "; Kind.TRANSLATED -> "↪ çeviri  " }
        Lang.AR -> when (kind) { Kind.HEARD -> "🎤 مسموع  "; Kind.TYPED -> "✍️ مكتوب  "; Kind.TRANSLATED -> "↪ ترجمة  " }
        Lang.EN -> when (kind) { Kind.HEARD -> "🎤 heard  "; Kind.TYPED -> "✍️ typed  "; Kind.TRANSLATED -> "↪ translation  " }
    }

    private fun append(lang: Lang, text: String, kind: Kind) {
        val translated = kind == Kind.TRANSLATED
        val view = if (lang == Lang.TR) trLog else partnerLog
        val scroll = if (lang == Lang.TR) trScroll else partnerScroll
        val sb = SpannableStringBuilder(view.text)
        if (sb.isNotEmpty()) sb.append("\n\n")
        // Start each entry with an invisible direction mark so Arabic lines run right-to-left
        // and English lines left-to-right inside the same view.
        sb.append(if (lang.rtl) "\u200F" else "\u200E")
        val label = label(lang, kind)
        val start = sb.length
        sb.append(label)
        sb.setSpan(ForegroundColorSpan(getColor(R.color.muted)), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(0.7f), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val textStart = sb.length
        sb.append(text)
        if (translated) {
            sb.setSpan(StyleSpan(Typeface.BOLD), textStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(RelativeSizeSpan(1.25f), textStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        view.text = sb
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun setStatus(s: String) { status.text = s }

    override fun onDestroy() {
        listener?.stop()
        listener?.release()
        speaker.shutdown()
        translator.close()
        val engine = asr
        asrExecutor.execute { engine?.release() }
        asrExecutor.shutdown()
        neural?.stop()
        val voice = neural
        ttsExecutor.execute { voice?.release() }
        ttsExecutor.shutdown()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val REQ_MIC = 1
        private const val TAG = "Tercuman"
    }
}
