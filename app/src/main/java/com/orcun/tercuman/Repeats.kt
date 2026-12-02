package com.orcun.tercuman

/**
 * Whisper sometimes loops on noise or a long pause and writes the same sentence or phrase again and again
 * ("Teşekkürler. Teşekkürler. Teşekkürler."). With the higher token limit from #25 such loops can run longer, so
 * three or more back-to-back copies are cut to one before translation. Pure.
 */
object Repeats {

    /** Sentences (split after . ! ? ؟ and the Arabic comma-free end marks) repeated back to back keep one copy. */
    private fun collapseSentences(text: String): String {
        val parts = Regex("""(?<=[.!?؟])\s+""").split(text.trim())
        val out = ArrayList<String>()
        for (p in parts) if (out.isEmpty() || norm(out.last()) != norm(p)) out += p
        return if (parts.size - out.size >= 2) out.joinToString(" ") else text.trim()
    }

    /**
     * A run of words repeated many times in a row keeps one copy: one word needs 5 copies, a phrase of 2 to 4 words
     * needs 4, so emphasis ("çok çok çok", "no no no") stays as spoken. Digits and number words are never cut:
     * "beş sıfır sıfır sıfır" is 5000, not a loop.
     */
    private fun collapseWords(text: String): String {
        val w = text.split(Regex("""\s+""")).filter { it.isNotEmpty() }.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            loop@ for (n in 1..4) {
                var i = 0
                while (i + 3 * n <= w.size) {
                    var reps = 1
                    while (i + (reps + 1) * n <= w.size && (0 until n).all { k -> norm(w[i + k]) == norm(w[i + reps * n + k]) }) reps++
                    // A single number word ("sıfır sıfır sıfır sıfır sıfır") or a phrase made only of numbers is
                    // a number, not a loop; "bir şey bir şey bir şey bir şey" is still a loop.
                    val numeric = (0 until n).all { k -> Numbers.isNumberWord(norm(w[i + k])) }
                    if (reps >= (if (n == 1) 5 else 4) && !numeric) {
                        // The kept copy takes the last copy's punctuation, so the sentence still ends.
                        w[i + n - 1] = w[i + reps * n - 1]
                        repeat((reps - 1) * n) { w.removeAt(i + n) }
                        changed = true
                        break@loop
                    }
                    i++
                }
            }
        }
        return w.joinToString(" ")
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    fun clean(text: String): String = collapseWords(collapseSentences(text))
}
