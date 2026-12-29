package com.orcun.tercuman

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The split screen. Pipeline work lives in [Conversation], downloads in [Setup], speech output in [VoiceOutput]. */
class MainActivity : Activity(), Conversation.Ui {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var models: ModelStore
    private lateinit var voice: VoiceOutput
    private lateinit var conversation: Conversation
    private lateinit var setupFlow: Setup

    private lateinit var status: TextView
    private lateinit var talkTr: Button
    private lateinit var talkPartner: Button
    private lateinit var level: ProgressBar
    /** Last talk, translation or tap; the screen stays on for [Screen.AWAKE_MS] after it. */
    private var lastActivity = 0L
    private val awakeCheck = object : Runnable {
        override fun run() {
            val on = Screen.stayAwake(lastActivity, System.currentTimeMillis())
            if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            status.postDelayed(this, 30_000)
        }
    }

    private fun touched() {
        lastActivity = System.currentTimeMillis()
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun applyContrast(high: Boolean) {
        val p = Screen.palette(high)
        findViewById<View>(R.id.trHalf).setBackgroundColor(p.trBg)
        findViewById<View>(R.id.arHalf).setBackgroundColor(p.partnerBg)
        findViewById<TextView>(R.id.trLog).setTextColor(p.ink)
        findViewById<TextView>(R.id.arLog).setTextColor(p.ink)
    }
    private val history by lazy { History(java.io.File(filesDir, "history.tsv")) }
    /** The talk button being held; the other one is ignored until it is let go. */
    private var activeTalk: Button? = null
    private lateinit var setup: Button
    private lateinit var trLog: Transcript
    private lateinit var partnerLog: Transcript

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        talkTr = findViewById(R.id.talkTr)
        talkPartner = findViewById(R.id.talkPartner)
        level = findViewById(R.id.level)
        setup = findViewById(R.id.setup)
        trLog = Transcript(findViewById(R.id.trLog), findViewById(R.id.trScroll), getColor(R.color.muted))
        partnerLog = Transcript(findViewById(R.id.arLog), findViewById(R.id.arScroll), getColor(R.color.muted))

        models = ModelStore(filesDir)
        val speaker = Speaker(this) { refreshReadiness() }
        voice = VoiceOutput(models, speaker)
        voice.mode = runCatching { VoiceOutput.Mode.valueOf(prefs().getString("voice", null)!!) }.getOrDefault(VoiceOutput.Mode.FEMALE)
        val translation = TranslationChain(listOf(MlKitEngine()))
        val dumps = if (BuildConfig.DEBUG) java.io.File(filesDir, "utterances") else null
        conversation = Conversation(scope, assets, models, translation, voice, this, dumps)
        setupFlow = Setup(models, translation, speaker, voice)

        wireTalkButton(talkTr, Side.OWNER)
        wireTalkButton(talkPartner, Side.PARTNER)
        setup.setOnClickListener { runSetup() }
        findViewById<Button>(R.id.mode).setOnClickListener { cycleMode(it as Button) }
        findViewById<Button>(R.id.voice).apply {
            text = voice.mode.label
            setOnClickListener {
                voice.mode = VoiceOutput.Mode.entries[(voice.mode.ordinal + 1) % VoiceOutput.Mode.entries.size]
                text = voice.mode.label
                prefs().edit().putString("voice", voice.mode.name).apply()
                refreshReadiness()
                conversation.lastSpokenLang()?.let { conversation.replay(it) }
            }
        }
        findViewById<Button>(R.id.flip).setOnClickListener {
            val half = findViewById<View>(R.id.trHalf)
            half.rotation = if (half.rotation == 0f) 180f else 0f
        }
        conversation.aedToTry = prefs().getFloat("aedToTry", 0f).takeIf { it > 0f }?.toDouble()
        conversation.rateSavedAt = prefs().getLong("aedToTryAt", 0L)
        findViewById<Button>(R.id.trBig).setOnClickListener { showBig(trLog) }
        findViewById<Button>(R.id.arBig).setOnClickListener { showBig(partnerLog) }
        findViewById<Button>(R.id.phrases).setOnClickListener { pickCategory() }
        findViewById<Button>(R.id.more).setOnClickListener { moreMenu() }
        findViewById<Button>(R.id.trReplay).setOnClickListener { conversation.replay(Lang.TR) }
        findViewById<Button>(R.id.arReplay).setOnClickListener { conversation.replay(conversation.partner) }
        findViewById<TextView>(R.id.partnerLabel).setOnClickListener {
            conversation.partner = if (conversation.partner == Lang.AR) Lang.EN else Lang.AR
        }
        wireInput(R.id.trInput, R.id.trSend) { Lang.TR }
        wireInput(R.id.arInput, R.id.arSend) { conversation.partner }
        conversation.partner = Lang.AR
        applyTextScale(prefs().getFloat("textScale", 1f))
        applyContrast(prefs().getBoolean("highContrast", false))
        if (!prefs().getBoolean("guideSeen", false)) showGuide()
        history.load().forEach {
            (if (it.lang == Lang.TR) trLog else partnerLog).append(it.lang, it.text, it.kind)
            if (it.kind == Conversation.Kind.TRANSLATED) conversation.remember(it.lang, it.text)
        }

        conversation.start()
        refreshReadiness()
        voice.warmUp(scope)
        debugHook(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        debugHook(intent)
    }

    /**
     * Debug builds only, for adb-driven tests: `--ez setup true` runs setup, `--ez selftest true` the self-test, `--es engine <name>` puts that
     * translation engine first, `--es lang tr|ar|en --es text '…'` translates as if typed, `--es wav <path>`
     * feeds a 16 kHz mono WAV as if it came from the microphone (`--es side owner|partner` as if that button was held), `--ef denoise 0..1` sets the noise filter mix.
     */
    private fun debugHook(i: Intent?) {
        if (!BuildConfig.DEBUG || i == null) return
        if (i.getBooleanExtra("setup", false)) runSetup()
        if (i.getBooleanExtra("selftest", false)) runSelfTest()
        // --ef denoise 0..1 fixes the filter mix; a negative value goes back to the adaptive mix.
        if (i.hasExtra("denoise")) conversation.denoiseMix = i.getFloatExtra("denoise", -1f).takeIf { it >= 0f }?.coerceAtMost(1f)
        i.getStringExtra("engine")?.let { e ->
            if (!conversation.translation.prefer(e)) Log.w(TAG, "unknown engine $e, have ${conversation.translation.names}")
        }
        i.getStringExtra("text")?.let { t ->
            conversation.submitText(t, Lang.entries.firstOrNull { it.code == i.getStringExtra("lang") } ?: Lang.TR)
        }
        val path = i.getStringExtra("wav") ?: return
        scope.launch {
            Log.i(TAG, "debug wav $path")
            val samples = runCatching { withContext(Dispatchers.IO) { Wav.readPcm16(java.io.File(path).readBytes()) } }
                .getOrElse { Log.w(TAG, "debug wav unreadable: $path ($it)"); return@launch }
            Log.i(TAG, "queued ${samples.size} samples")
            val side = when (i.getStringExtra("side")) { "owner" -> Side.OWNER; "partner" -> Side.PARTNER; else -> Side.ANY }
            conversation.submitAudio(samples, side)
        }
    }

    // ---------- readiness / setup ----------

    private fun refreshReadiness() {
        scope.launch {
            if (setupFlow.running) return@launch
            val m = setupFlow.missing()
            if (setupFlow.running) return@launch
            if (m.isEmpty) {
                setup.visibility = View.GONE
                warmTranslation()
                if (!conversation.isTalking) status(Conversation.READY_TEXT + listOfNotNull(volumeWarning(), memoryWarning()).joinToString("") { "\n$it" })
                conversation.preload()
            } else {
                setup.visibility = View.VISIBLE
                status("Eksik: " + m.describe().joinToString(", "))
            }
        }
    }

    private var translationWarm = false

    /** Once per start: load every translation direction now so the first real sentence is not the slow one. */
    private fun warmTranslation() {
        if (translationWarm) return
        translationWarm = true
        scope.launch {
            val dirs = listOf(Lang.TR to Lang.AR, Lang.AR to Lang.TR, Lang.TR to Lang.EN, Lang.EN to Lang.TR)
            Log.i(TAG, "translation warm-up " + conversation.translation.warmUp(dirs).joinToString(", "))
        }
    }

    private fun runSetup() {
        if (setupFlow.running) return
        setup.isEnabled = false
        scope.launch {
            try {
                setupFlow.run(status = { s -> runOnUiThread { status(s) } }, openVoiceInstall = ::openTtsVoiceInstall)
                refreshReadiness()
                voice.warmUp(scope)
            } catch (e: Exception) {
                Log.e(TAG, "setup failed", e)
                status("Hazırlık hatası: ${e.message}")
            } finally {
                setup.isEnabled = true
            }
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
        touched()
        status.post(awakeCheck)
    }

    // ---------- push to talk ----------

    /** Records while the button is held; letting go (or sliding off it) sends the clip as [side]'s speech. */
    private fun wireTalkButton(b: Button, side: Side) = b.setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (activeTalk == null && canTalk()) {
                touched()
                activeTalk = b
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                conversation.startTalking(side); talkLook(b, true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (activeTalk === b) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    conversation.stopTalking(); talkLook(b, false)
                    activeTalk = null
                }
                if (e.actionMasked == MotionEvent.ACTION_UP) v.performClick()
            }
        }
        true
    }

    private fun canTalk(): Boolean {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return false
        }
        if (!models.isReady()) { status("Önce 'Hazırla' ile konuşma modellerini indir."); return false }
        return true
    }

    private fun talkLook(b: Button, live: Boolean) {
        val idle = if (b === talkTr) R.color.talk_tr else R.color.talk_idle
        b.backgroundTintList = ColorStateList.valueOf(getColor(if (live) R.color.talk_live else idle))
        level.visibility = if (live) View.VISIBLE else View.INVISIBLE
        if (!live) level.progress = 0
    }

    override fun level(value: Float) { level.progress = (value * 100).toInt() }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) status(Conversation.READY_TEXT)
        else if (requestCode == REQ_MIC) status("Mikrofon izni olmadan sadece yazılı çeviri çalışır.")
    }

    private fun cycleMode(b: Button) {
        val next = when (conversation.forced) { null -> Lang.TR; Lang.TR -> Lang.AR; Lang.AR -> Lang.EN; Lang.EN -> null }
        conversation.forced = next
        next?.let { if (it != Lang.TR) conversation.partner = it }
        b.text = "Dil: " + (next?.code?.uppercase() ?: "Oto")
    }

    private fun wireInput(inputId: Int, sendId: Int, lang: () -> Lang) {
        val input = findViewById<EditText>(inputId)
        val send = {
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) { conversation.submitText(t, lang()); input.text.clear() }
        }
        findViewById<Button>(sendId).setOnClickListener { send() }
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEND) { send(); true } else false
        }
    }

    private fun showBig(half: Transcript) {
        val (lang, text) = half.lastTranslation ?: run { status("Henüz gösterilecek çeviri yok."); return }
        BigView.show(this, text, lang) { conversation.replay(lang) }
    }

    private val phrasebook by lazy {
        runCatching { Phrasebook.parse(assets.open("phrasebook.tsv").bufferedReader().readText()) }
            .onFailure { Log.e(TAG, "phrasebook unreadable", it) }.getOrDefault(emptyList())
    }

    /** 📖: category, then phrase; the phrase is spoken in the partner's language and can be shown big. */
    private fun pickCategory() {
        val cats = Phrasebook.categories(phrasebook)
        AlertDialog.Builder(this).setTitle("Hazır cümleler")
            .setItems(cats.toTypedArray()) { _, i -> pickPhrase(phrasebook.filter { it.category == cats[i] }) }
            .show()
    }

    private fun pickPhrase(list: List<Phrasebook.Phrase>) {
        val lang = conversation.partner
        val rows = list.map { "${it.tr}\n${it.text(lang)}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle(list.first().category)
            .setItems(rows) { _, i -> conversation.sayPhrase(list[i]) }
            .show()
    }

    /** Lira per dirham for the 💰 price line. Typed once; offline, so the owner keeps it current. */
    private fun askRate() {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "örnek: 12,4"
            conversation.aedToTry?.let { setText(Numbers.format(it)) }
        }
        AlertDialog.Builder(this)
            .setTitle("1 dirhem (AED) kaç TL?")
            .setMessage("Fiyatlar 💰 satırında TL karşılığıyla gösterilir. Boş bırakırsanız sadece dirhem gösterilir.")
            .setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                val v = input.text.toString().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
                conversation.aedToTry = v
                val now = System.currentTimeMillis()
                conversation.rateSavedAt = now
                prefs().edit().putFloat("aedToTry", v?.toFloat() ?: 0f).putLong("aedToTryAt", now).apply()
                status(if (v == null) "Kur silindi." else "Kur: 1 AED = ${Numbers.format(v)} TL")
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun prefs() = getSharedPreferences("tercuman", MODE_PRIVATE)

    // ---------- Conversation.Ui ----------

    override fun status(text: String) { status.text = text }

    /** Switches the bottom half between Arabic (right-to-left) and English. */
    override fun partnerChanged(lang: Lang) {
        val ar = lang == Lang.AR
        findViewById<View>(R.id.arHalf).layoutDirection = if (lang.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        findViewById<TextView>(R.id.partnerLabel).text = if (ar) "العربية  ⇄ EN" else "ENGLISH  ⇄ عربي"
        findViewById<Button>(R.id.arReplay).text = if (ar) "🔊 إعادة" else "🔊 Repeat"
        talkPartner.text = if (ar) "🎤 عربي" else "🎤 English"
        fillQuickReplies(lang)
        findViewById<Button>(R.id.arSend).text = if (ar) "ترجم" else "Translate"
        findViewById<EditText>(R.id.arInput).apply {
            hint = if (ar) "اكتب بالعربية…" else "Type in English…"
            textDirection = if (lang.rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        }
    }

    /** Chips under the other person's log: the 🔢 price pad and quick answers, in their language. */
    private fun fillQuickReplies(lang: Lang) {
        val row = findViewById<android.widget.LinearLayout>(R.id.quick)
        row.removeAllViews()
        fun chip(label: String, onTap: () -> Unit) = row.addView(Button(this, null, android.R.attr.buttonStyleSmall).apply {
            text = label; isAllCaps = false; setOnClickListener { onTap() }
        })
        chip("🔢") { askPartnerPrice(lang) }
        row.getChildAt(row.childCount - 1).contentDescription = QuickReplies.pricePadTitle(lang)
        QuickReplies.all.forEach { r -> chip(r.label(lang)) { conversation.partnerReply(r) } }
    }

    private fun askPartnerPrice(lang: Lang) {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            textSize = 32f
            gravity = android.view.Gravity.CENTER
        }
        AlertDialog.Builder(this).setTitle(QuickReplies.pricePadTitle(lang)).setView(input)
            .setPositiveButton(if (lang == Lang.AR) "تم" else "OK") { _, _ ->
                Numbers.amount(input.text.toString())?.takeIf { it > 0 }?.let { conversation.partnerPrice(it) }
            }
            .show()
    }

    override fun show(lang: Lang, text: String, kind: Conversation.Kind) {
        touched()
        (if (lang == Lang.TR) trLog else partnerLog).append(lang, text, kind)
        runCatching { history.add(History.Entry(System.currentTimeMillis(), lang, kind, text)) }
            .onFailure { Log.w(TAG, "history write failed", it) }
    }

    override fun memoryWarning(): String? {
        val info = android.app.ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(info)
        return Health.memoryWarning(info.availMem / (1024 * 1024), info.lowMemory)
    }

    override fun volumeWarning(): String? {
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        val s = android.media.AudioManager.STREAM_MUSIC
        return VolumeCheck.warning(am.getStreamVolume(s), am.getStreamMaxVolume(s))
    }

    /** ⋯: share or clear the conversation, set the dirham rate, run the offline self-test. */
    private fun moreMenu() {
        AlertDialog.Builder(this)
            .setItems(arrayOf("🚕 Adres kartları", "✎ Son duyulanı düzelt", "📤 Konuşmayı paylaş", "🗑 Konuşmayı temizle", "💱 Dirhem kuru", "🔠 Yazı boyutu", "🌞 Güneş modu (yüksek kontrast)", "❓ Nasıl kullanılır", "ℹ Hakkında ve lisanslar", "🧪 Kendini sına (çevrimdışı)")) { _, i ->
                when (i - 2) {
                    -2 -> placesMenu()
                    -1 -> correctLastHeard()
                    0 -> {
                        val text = History.render(history.load())
                        if (text.isBlank()) status("Paylaşılacak konuşma yok.")
                        else startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Konuşmayı paylaş"))
                    }
                    1 -> { trLog.clear(); partnerLog.clear(); conversation.clearHistory(); history.clear(); status("Konuşma temizlendi.") }
                    2 -> askRate()
                    3 -> askTextSize()
                    4 -> {
                        val high = !prefs().getBoolean("highContrast", false)
                        prefs().edit().putBoolean("highContrast", high).apply()
                        applyContrast(high)
                        status(if (high) "Güneş modu açık." else "Güneş modu kapalı.")
                    }
                    5 -> showGuide()
                    6 -> AlertDialog.Builder(this).setTitle("ℹ Hakkında").setMessage(About.text(BuildConfig.VERSION_NAME))
                        .setPositiveButton("Tamam", null).show()
                    else -> runSelfTest()
                }
            }
            .show()
    }

    private fun showGuide() {
        AlertDialog.Builder(this).setTitle(Guide.TITLE).setMessage(Guide.text)
            .setPositiveButton("Anladım") { _, _ -> prefs().edit().putBoolean("guideSeen", true).apply() }
            .setCancelable(false)
            .show()
    }

    private fun applyTextScale(scale: Float) { trLog.scale = scale; partnerLog.scale = scale }

    private fun askTextSize() {
        val current = Guide.sizeIndex(prefs().getFloat("textScale", 1f))
        AlertDialog.Builder(this).setTitle("Yazı boyutu")
            .setSingleChoiceItems(Guide.sizes.map { it.first }.toTypedArray(), current) { d, i ->
                val s = Guide.sizes[i].second
                applyTextScale(s)
                prefs().edit().putFloat("textScale", s).apply()
                d.dismiss()
            }
            .show()
    }

    private fun places() = Places.decode(prefs().getString("places", null))

    /** 🚕: saved addresses; one tap shows the card full screen for the driver, "+ Yeni" adds one. */
    private fun placesMenu() {
        val list = places()
        val rows = list.map { it.name } + "＋ Yeni adres ekle"
        AlertDialog.Builder(this).setTitle("🚕 Adres kartları")
            .setItems(rows.toTypedArray()) { _, i ->
                if (i == list.size) addPlace() else BigView.show(this, Places.card(list[i]), Lang.AR)
            }
            .show()
    }

    private fun addPlace() {
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(48, 16, 48, 0) }
        val name = EditText(this).apply { hint = "Yer adı (örnek: otelin adı)" }
        val address = EditText(this).apply { hint = "Adres (İngilizce ya da Arapça, kartvizitten)" }
        box.addView(name); box.addView(address)
        AlertDialog.Builder(this).setTitle("Yeni adres").setView(box)
            .setPositiveButton("Kaydet") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isEmpty()) return@setPositiveButton
                prefs().edit().putString("places", Places.encode(Places.upsert(places(), Places.Place(n, address.text.toString().trim())))).apply()
                status("Kaydedildi: $n")
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    /** Edit the newest recognised sentence (either half, newest first) and translate it again as typed text. */
    private fun correctLastHeard() {
        val (lang, text) = listOfNotNull(trLog.lastHeard, partnerLog.lastHeard).let { both ->
            // Prefer the half that spoke last: its entry is the newer one in the saved history.
            val newest = history.load().lastOrNull { it.kind == Conversation.Kind.HEARD }
            both.firstOrNull { newest != null && it.first == newest.lang && it.second == newest.text } ?: both.firstOrNull()
        } ?: run { status("Düzeltilecek bir konuşma yok."); return }
        val input = EditText(this).apply {
            setText(text); setSelection(text.length)
            textDirection = if (lang.rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        }
        AlertDialog.Builder(this).setTitle("✎ Düzelt (${lang.trName})").setView(input)
            .setPositiveButton("Tekrar çevir") { _, _ ->
                input.text.toString().trim().takeIf { it.isNotEmpty() }?.let { conversation.submitText(it, lang) }
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun isOffline(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        return cm.activeNetwork == null
    }

    /** Speaks, hears and translates one sentence per language with the phone's own models; shows a report. */
    private fun runSelfTest() {
        if (!models.isReady()) { status("Önce 'Hazırla' ile modelleri indirin."); return }
        val dialog = AlertDialog.Builder(this).setTitle("🧪 Kendini sına").setMessage("Başlıyor…")
            .setPositiveButton("Tamam", null).show()
        scope.launch {
            val results = conversation.selfTest { p -> dialog.setMessage(p) }
            val report = SelfTest.report(results, isOffline(), memoryWarning())
            Log.i(TAG, "selftest report:\n$report")
            dialog.setMessage(report)
        }
    }

    override fun onPause() {
        status.removeCallbacks(awakeCheck)
        activeTalk?.let { conversation.stopTalking(); talkLook(it, false) }
        activeTalk = null
        super.onPause()
    }

    override fun onDestroy() {
        conversation.release()
        voice.release()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val REQ_MIC = 1
        const val TAG = "Tercuman"
    }
}
