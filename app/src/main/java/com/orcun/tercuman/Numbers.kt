package com.orcun.tercuman

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Finds prices in recognised or translated text (TR, AR, EN), in digits (Western or Arabic-Indic) or in number
 * words, so the app can show them large with a lira estimate. Pure; issue #9.
 */
object Numbers {

    enum class Currency(val label: String) { AED("AED"), TRY("TL"), USD("USD"), EUR("EUR") }

    data class Price(val amount: Double, val currency: Currency)

    fun westernDigits(s: String): String = buildString(s.length) {
        for (c in s) append(
            when (c) {
                in '٠'..'٩' -> '0' + (c - '٠')
                in '۰'..'۹' -> '0' + (c - '۰')
                '٫' -> '.'
                '٬' -> ','
                else -> c
            },
        )
    }

    private val currencyWords: Map<String, Currency> = buildMap {
        listOf("dirhem", "dirhemi", "dirhemlik", "dirham", "dirhams", "aed", "dhs", "dh", "درهم", "دراهم", "درهما", "درهماً")
            .forEach { put(it, Currency.AED) }
        listOf("lira", "liralık", "tl", "ليرة", "ليرات").forEach { put(it, Currency.TRY) }
        listOf("dolar", "dollar", "dollars", "usd", "$", "دولار").forEach { put(it, Currency.USD) }
        listOf("euro", "euros", "avro", "eur", "€", "يورو").forEach { put(it, Currency.EUR) }
    }

    /** Currency marks that may stand before the amount ("AED 55", "$12"). */
    private val prefixCurrencies = setOf("aed", "dhs", "$", "usd", "€", "eur")

    private const val HUNDRED = -100L
    private const val THOUSAND = -1000L

    private val numberWords: Map<String, Long> = buildMap {
        // Turkish
        listOf("bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz").forEachIndexed { i, w -> put(w, i + 1L) }
        listOf("on", "yirmi", "otuz", "kırk", "elli", "altmış", "yetmiş", "seksen", "doksan").forEachIndexed { i, w -> put(w, (i + 1L) * 10) }
        put("yüz", HUNDRED); put("bin", THOUSAND)
        // English
        listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
            "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen").forEachIndexed { i, w -> put(w, i + 1L) }
        listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety").forEachIndexed { i, w -> put(w, (i + 2L) * 10) }
        put("hundred", HUNDRED); put("thousand", THOUSAND)
        // Arabic (MSA and common Gulf spellings)
        val units = listOf(
            listOf("واحد", "واحدة"), listOf("اثنين", "اثنان", "إثنين"), listOf("ثلاث", "ثلاثة"), listOf("أربع", "أربعة", "اربع", "اربعة"),
            listOf("خمس", "خمسة"), listOf("ست", "ستة"), listOf("سبع", "سبعة"), listOf("ثمان", "ثمانية", "ثماني"), listOf("تسع", "تسعة"),
        )
        units.forEachIndexed { i, ws -> ws.forEach { put(it, i + 1L) } }
        listOf("عشر", "عشرة").forEach { put(it, 10) }
        val tens = listOf("عشرين", "ثلاثين", "أربعين", "خمسين", "ستين", "سبعين", "ثمانين", "تسعين")
        tens.forEachIndexed { i, w -> put(w, (i + 2L) * 10); put(w.dropLast(2) + "ون", (i + 2L) * 10) }
        put("اربعين", 40); put("اربعون", 40)
        listOf("مئة", "مائة", "مية", "ميه").forEach { put(it, HUNDRED) }
        listOf("مئتين", "مائتين", "ميتين", "مئتان").forEach { put(it, 200) }
        listOf("ثلاث", "أربع", "اربع", "خمس", "ست", "سبع", "ثمان", "تسع").forEach { u ->
            val v = when (u) { "ثلاث" -> 3L; "أربع", "اربع" -> 4L; "خمس" -> 5L; "ست" -> 6L; "سبع" -> 7L; "ثمان" -> 8L; else -> 9L } * 100
            listOf("مئة", "مائة", "مية").forEach { put(u + it, v) }
        }
        listOf("ألف", "الف").forEach { put(it, THOUSAND) }
        listOf("ألفين", "الفين", "ألفان").forEach { put(it, 2000) }
    }

    /** Words that may sit inside a spoken number. */
    private val connectors = setOf("and", "a", "و", "ve")

    private val tokenRe = Regex("""\d+(?:[.,]\d+)*|[\p{L}\p{M}]+|[$€]""")

    /** The number a word stands for, also with an Arabic "و" (and) or "ب" (for) stuck to its front. */
    /** [map] value for [w], retrying with dotless ı for Turkish words written in capitals ("ALTI" -> "alti"). */
    private fun <V> lookup(map: Map<String, V>, w: String): V? = map[w] ?: if ('i' in w) map[w.replace('i', 'ı')] else null

    private fun wordValue(w: String): Long? = lookup(numberWords, w)
        ?: if (w.length > 2 && (w[0] == 'و' || w[0] == 'ب')) numberWords[w.substring(1)] else null

    /** True for digits and for number words in TR, EN or AR (lowercase, letters and digits only). */
    fun isNumberWord(w: String): Boolean = w.isNotEmpty() && (westernDigits(w).all { it.isDigit() } || wordValue(w) != null ||
        w in setOf("sıfır", "sifir", "zero", "صفر"))

    /** A typed amount like "1,500", "1.250", "12,50", "5." or ".5" (thousands groups of three), or null. */
    fun amount(typed: String): Double? {
        val t = westernDigits(typed.trim()).trimEnd('.', ',')
        // ".500" is half, not five hundred: a leading separator always starts decimals.
        if (t.startsWith('.') || t.startsWith(',')) return t.substring(1).takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.let { "0.$it".toDouble() }
        if (!Regex("\\d+(?:[.,]\\d+)*").matches(t)) return null
        return digitsValue(t)
    }

    private fun digitsValue(t: String): Double {
        val groups = t.split('.', ',')
        if (groups.size == 1) return t.toDouble()
        val last = groups.last()
        return if (last.length == 3) groups.joinToString("").toDouble()
        else (groups.dropLast(1).joinToString("") + "." + last).toDouble()
    }

    /** True when [next] cannot continue a number ending in [last]: unit after unit, ten after ten or unit. */
    private fun isRangeStep(last: Long, next: Long, joined: Boolean): Boolean {
        val lastUnit = last in 1..9
        return when {
            next in 1..19 -> lastUnit || last in 11..19   // "beş on", "iki üç"; "on beş" (15) is fine
            next in 20..90 && next % 10 == 0L -> last < 100 && !(lastUnit && joined) // "twenty thirty"; not "خمسة وعشرين"
            else -> false
        }
    }

    private fun combine(values: List<Long>): Long {
        var total = 0L
        var current = 0L
        for (v in values) when (v) {
            HUNDRED -> current = (if (current == 0L) 1 else current) * 100
            THOUSAND -> { total += (if (current == 0L) 1 else current) * 1000; current = 0 }
            else -> current += v
        }
        return total + current
    }

    /** Prices in [text], in order of appearance, each listed once. */
    fun prices(text: String): List<Price> {
        // "İ".lowercase(ROOT) leaves a combining dot ("i̇ki"), so it is folded by hand first. A capital I lowercases
        // to "i", so "KIRK" becomes "kirk"; lookups retry with "ı" (see [lookup]).
        val folded = westernDigits(text).replace('İ', 'i').lowercase(Locale.ROOT)
        val tokens = tokenRe.findAll(folded).map { it.value }.toList()
        val out = ArrayList<Price>()
        var i = 0
        while (i < tokens.size) {
            val start = i
            var amount: Double? = null
            var fromDigits = false
            if (tokens[i][0].isDigit()) {
                amount = digitsValue(tokens[i]); i++; fromDigits = true
                // "5 bin dirhem", "2 thousand dirhams": a scale word after the digits multiplies them.
                while (i < tokens.size) {
                    val v = wordValue(tokens[i])
                    if (v == HUNDRED) amount = amount!! * 100 else if (v == THOUSAND) amount = amount!! * 1000 else break
                    i++
                }
            } else if (wordValue(tokens[i]) != null || (tokens[i] == "a" && i + 1 < tokens.size && wordValue(tokens[i + 1]) != null)) {
                val values = ArrayList<Long>()
                var last: Long? = null // last unit or ten since the latest scale word
                var joined = false     // the word was tied to the previous one with Arabic "و"
                while (i < tokens.size) {
                    val v = wordValue(tokens[i])
                    if (v != null) {
                        joined = joined || (tokens[i][0] == 'و' && numberWords[tokens[i]] == null)
                        // "beş on lira", "twenty thirty": a spoken range or a correction, not one number. Keep the
                        // last one ("خمسة وعشرين" is fine: Arabic puts units before tens, joined by و).
                        if (v > 0 && last != null && isRangeStep(last, v, joined)) { values.clear() }
                        values += v
                        last = if (v > 0) v else null
                        joined = false
                        i++
                    } else if (tokens[i] in connectors && i + 1 < tokens.size && wordValue(tokens[i + 1]) != null) {
                        joined = tokens[i] == "و"; i++
                    } else break
                }
                if (values.isNotEmpty()) amount = combine(values).toDouble()
            }
            if (amount == null) { i++; continue }
            val after = tokens.getOrNull(i)?.let { lookup(currencyWords, it) }
            // "AED 55" yes, "AED on arrival" no: a currency before the amount needs digits.
            val before = tokens.getOrNull(start - 1)?.takeIf { fromDigits && it in prefixCurrencies }?.let { currencyWords[it] }
            val cur = after ?: before
            if (cur != null) {
                out += Price(amount, cur)
                if (after != null) i++
            }
        }
        return out.distinct()
    }

    /** Turkish style: 1.250 and 12,5. */
    fun format(x: Double): String {
        val whole = x.roundToLong()
        if (kotlin.math.abs(x - whole) < 0.005) return "%,d".format(Locale.forLanguageTag("tr-TR"), whole)
        return "%,.2f".format(Locale.forLanguageTag("tr-TR"), x).trimEnd('0').trimEnd(',')
    }

    /** A reminder when the lira rate was typed more than [days] days ago (rates move), else null. */
    fun rateNote(savedAtMs: Long, nowMs: Long, days: Int = 3): String? {
        if (savedAtMs <= 0) return null
        val age = ((nowMs - savedAtMs) / 86_400_000L).toInt()
        return if (age >= days) "Kur $age gün önce girildi, güncel olmayabilir (⋯ → Dirhem kuru)." else null
    }

    /** One line for the Turkish half, or null when there is no price. [aedToTry] null = rate not set. */
    fun priceLine(prices: List<Price>, aedToTry: Double?): String? {
        if (prices.isEmpty()) return null
        return "💰 " + prices.joinToString(" · ") { p ->
            val base = "${format(p.amount)} ${p.currency.label}"
            if (p.currency == Currency.AED && aedToTry != null) "$base ≈ ${format((p.amount * aedToTry).roundToLong().toDouble())} TL" else base
        }
    }
}
