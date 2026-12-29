package com.orcun.tercuman

/**
 * Pure parts of the offline self-test (#6): the app speaks a known sentence with its own neural voice, hears it back
 * through the noise filter and Whisper, and translates it. Round-tripping through the phone's own models checks
 * every stage without a microphone, a second person or a network.
 */
object SelfTest {

    data class Case(val lang: Lang, val text: String)

    val cases = listOf(
        Case(Lang.TR, "Bu elbisenin fiyatı ne kadar?"),
        Case(Lang.AR, "كم سعر هذا القميص؟"),
        Case(Lang.EN, "Where is the metro station?"),
    )

    data class Result(
        val case: Case,
        val heard: String,
        val heardLang: Lang?,
        val translated: String,
        val voiceMs: Long,
        val asrMs: Long,
        val translateMs: Long,
        val error: String? = null,
    ) {
        val similarity get() = similarity(case.text, heard)
        val ok get() = error == null && heardLang == case.lang && similarity >= MIN_SIMILARITY && translated.isNotBlank()
    }

    const val MIN_SIMILARITY = 0.6

    /** Linear resampling, enough for speech going into Whisper's 16 kHz front end. */
    fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to || x.isEmpty()) return x
        val n = (x.size.toLong() * to / from).toInt()
        return FloatArray(n) { i ->
            val pos = i.toDouble() * from / to
            val j = pos.toInt()
            val f = (pos - j).toFloat()
            val a = x[j.coerceAtMost(x.size - 1)]
            val b = x[(j + 1).coerceAtMost(x.size - 1)]
            a + (b - a) * f
        }
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() || it == ' ' }.split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    /** 1 minus the character error rate after dropping case and punctuation; 1 = identical. */
    fun similarity(ref: String, hyp: String): Double {
        val r = norm(ref)
        val h = norm(hyp)
        if (r.isEmpty()) return if (h.isEmpty()) 1.0 else 0.0
        var prev = IntArray(h.length + 1) { it }
        for (i in 1..r.length) {
            val cur = IntArray(h.length + 1)
            cur[0] = i
            for (j in 1..h.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (r[i - 1] == h[j - 1]) 0 else 1)
            prev = cur
        }
        return (1.0 - prev[h.length].toDouble() / r.length).coerceAtLeast(0.0)
    }

    private fun sec(ms: Long) = "%.1f".format(java.util.Locale.ROOT, ms / 1000.0).replace('.', ',')

    /** Turkish report, one line per language, plus the network note. */
    fun report(results: List<Result>, offline: Boolean, memory: String? = null): String = buildString {
        appendLine(if (offline) "📴 İnternet kapalı: gerçek çevrimdışı sınama." else "⚠️ İnternet açık. Uçak modunda tekrar deneyin.")
        memory?.let { appendLine(it) }
        for (r in results) {
            append(if (r.ok) "✅ " else "❌ ").append(r.case.lang.trName).append(": ")
            if (r.error != null) { appendLine(r.error); continue }
            append("ses ${sec(r.voiceMs)} sn · tanıma ${sec(r.asrMs)} sn (%${(r.similarity * 100).toInt()}")
            append(r.heardLang?.let { ", ${it.code}" } ?: "").append(") · çeviri ${sec(r.translateMs)} sn")
            appendLine()
            appendLine("   duyulan: ${r.heard}")
            appendLine("   çeviri: ${r.translated}")
        }
        val ok = results.count { it.ok }
        append(if (ok == results.size) "Hepsi çalışıyor." else "$ok / ${results.size} çalışıyor.")
    }
}
