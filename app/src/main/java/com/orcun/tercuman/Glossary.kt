package com.orcun.tercuman

import java.util.Locale

/**
 * Repairs Dubai place names and travel words that Whisper mishears ("Burj Kalifane" → "Burj Khalifa ne",
 * "Abud Habib'e" → "Abu Dhabi'ye"), keeping Turkish case endings. Only Latin-script text (TR, EN) is touched.
 * Matching is fuzzy over 1 to 4 words glued together, so split or merged words are found too. Pure.
 */
object Glossary {

    // Declared first: the terms below fold their keys while the object initialises.
    private val tr = Locale.forLanguageTag("tr-TR")

    /** [attach]: the ending is glued on without an apostrophe (a common noun: "Nol kartı", not "Nol kart'ı"). */
    private class Term(val canonical: String, val lang: Lang? = null, val aliases: List<String> = emptyList(), val attach: Boolean = false) {
        val keys = listOf(fold(canonical)) + aliases.map(::fold)
    }

    private val terms = listOf(
        Term("Burj Khalifa", aliases = listOf("burc halife")),
        Term("Burj Al Arab"),
        Term("Dubai Mall"),
        Term("Mall of the Emirates"),
        Term("Dubai Marina"),
        Term("Palm Jumeirah"),
        Term("Jumeirah"),
        Term("Deira"),
        Term("Bur Dubai"),
        Term("Al Fahidi"),
        Term("Dubai Creek"),
        Term("Gold Souk"),
        Term("Spice Souk"),
        Term("Abu Dhabi", aliases = listOf("abu dabi", "abdabi", "abuzabi", "ebu dabi")),
        Term("Sharjah", aliases = listOf("şarja")),
        Term("Dubai Frame"),
        Term("Zabeel Park"),
        Term("Global Village"),
        Term("Miracle Garden"),
        Term("Al Barsha"),
        Term("Business Bay"),
        Term("Ibn Battuta"),
        Term("Nol kart", Lang.TR, attach = true),
        Term("Nol card", Lang.EN),
    )

    /** Lowercase letters only, Turkish letters folded to ASCII one for one (so positions line up). */
    fun fold(s: String): String = letters(s).map {
        when (it) { 'ı' -> 'i'; 'ö' -> 'o'; 'ü' -> 'u'; 'ş' -> 's'; 'ç' -> 'c'; 'ğ' -> 'g'; 'é' -> 'e'; 'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'; else -> it }
    }.joinToString("")

    private fun letters(s: String) = s.lowercase(tr).filter { it.isLetter() }

    // Turkish endings Whisper glues to a name (folded), and short words it glues on that stay separate words.
    private val endings = setOf(
        "", "a", "e", "i", "u", "ya", "ye", "yi", "yu", "da", "de", "ta", "te", "dan", "den", "tan", "ten",
        "in", "un", "nin", "nun", "yla", "yle", "la", "le", "daki", "deki", "taki", "teki", "dir", "dur",
    )
    private val separateWords = setOf("ne", "mi", "mu", "ile", "ve")

    private fun maxDistance(len: Int) = when { len < 5 -> 0; len < 10 -> 1; else -> 2 }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    private class Match(val words: Int, val term: Term, val rest: String, val score: Int)

    /** Best term for the words starting at [start], or null. */
    private fun match(tokens: List<String>, start: Int, lang: Lang): Match? {
        var best: Match? = null
        for (n in 1..minOf(4, tokens.size - start)) {
            val orig = letters(tokens.subList(start, start + n).joinToString(""))
            val folded = fold(orig)
            if (folded.isEmpty()) continue
            for (t in terms) {
                if (t.lang != null && t.lang != lang) continue
                for (k in t.keys) {
                    // The window must start where the name starts, or "to Burj Khalifa" would swallow "to".
                    if (folded[0] != k[0]) continue
                    val max = maxDistance(k.length)
                    for (len in maxOf(3, k.length - 2)..minOf(folded.length, k.length + 2)) {
                        val d = distance(folded.substring(0, len), k)
                        if (d > max) continue
                        val rest = folded.substring(len)
                        val ok = if (lang == Lang.TR) rest in endings || rest in separateWords else rest.isEmpty()
                        if (!ok) continue
                        val score = d * 10 + rest.length + n
                        if (best == null || score < best.score) best = Match(n, t, orig.substring(len), score)
                    }
                }
            }
        }
        return best
    }

    private fun isVowel(c: Char) = c in "aeıioöuü"

    private fun render(m: Match): String {
        val name = m.term.canonical
        val rest = m.rest
        if (rest.isEmpty()) return name
        if (fold(rest) in separateWords) return "$name $rest"
        val glue = when {
            !isVowel(name.last().lowercaseChar()) || !isVowel(rest.first()) -> rest
            rest.length == 1 -> "y$rest"                       // Abu Dhabi + e -> Abu Dhabi'ye
            rest == "ın" || rest == "in" || rest == "un" || rest == "ün" -> "n$rest"
            else -> rest
        }
        return if (m.term.attach) name + glue else "$name'$glue"
    }

    fun fix(text: String, lang: Lang): String {
        if (lang == Lang.AR || LangRouting.hasArabicScript(text)) return text
        val tokens = text.split(' ')
        val out = ArrayList<String>()
        var i = 0
        while (i < tokens.size) {
            val m = match(tokens, i, lang)
            if (m == null) { out += tokens[i]; i++; continue }
            val first = tokens[i]
            val last = tokens[i + m.words - 1]
            val lead = first.takeWhile { !it.isLetter() }
            val trail = last.takeLastWhile { !it.isLetter() }
            out += lead + render(m) + trail
            i += m.words
        }
        return out.joinToString(" ")
    }
}
