package com.orcun.tercuman

import java.util.Locale

enum class Lang(val code: String, val locale: Locale, val rtl: Boolean) {
    TR("tr", Locale.forLanguageTag("tr-TR"), false),
    AR("ar", Locale.forLanguageTag("ar"), true),
    EN("en", Locale.forLanguageTag("en-US"), false),
    ;

    /** Name shown to the Turkish user. */
    val trName: String get() = when (this) { TR -> "Türkçe"; AR -> "Arapça"; EN -> "İngilizce" }
}

/** Which talk button was held: the owner's means Turkish, the partner's means Arabic or English. */
enum class Side { OWNER, PARTNER, ANY }

/** Pure helpers for deciding which language an utterance was in and whether to keep it. */
object LangRouting {

    fun hasArabicScript(s: String): Boolean = s.any {
        val c = it.code
        c in 0x0600..0x06FF || c in 0x0750..0x077F || c in 0xFB50..0xFDFF || c in 0xFE70..0xFEFF
    }

    private const val TURKISH_LETTERS = "çğıişöüÇĞİŞÖÜ"
    fun hasTurkishLetters(s: String): Boolean = s.any { it in TURKISH_LETTERS && it != 'i' }

    /** Whisper reports languages as "tr", "<|tr|>" or similar. */
    fun normalize(raw: String): String = raw.trim().removePrefix("<|").removeSuffix("|>").lowercase()

    /**
     * Picks TR, AR or EN for an utterance. When Whisper detected some other language (Azerbaijani,
     * Persian, Urdu, German …) the text decides, and the caller should decode again with the
     * language forced, because the first pass was in the wrong language. A Latin-script guess
     * without Turkish letters goes to English only when the other person is speaking English.
     */
    fun route(rawLang: String, text: String, partner: Lang = Lang.AR): Pair<Lang, Boolean> =
        when (normalize(rawLang)) {
            "tr" -> Lang.TR to false
            "ar" -> Lang.AR to false
            "en" -> Lang.EN to false
            else -> when {
                hasArabicScript(text) -> Lang.AR
                hasTurkishLetters(text) -> Lang.TR
                partner == Lang.EN -> Lang.EN
                else -> Lang.TR
            } to true
        }

    /** The language to force for a clip from [side]; null = detect. The `Dil` override wins where it fits. */
    fun forcedFor(side: Side, forced: Lang?): Lang? = when (side) {
        Side.OWNER -> Lang.TR
        Side.PARTNER -> forced?.takeIf { it != Lang.TR }
        Side.ANY -> forced
    }

    /** Languages Whisper confuses Arabic with. */
    private val arabicLike = setOf("fa", "ur", "ps", "ku", "he")

    /**
     * Picks AR or EN for a clip from the partner's button (never TR). A Turkish or Azerbaijani guess means Whisper
     * was confused, so the current partner language is assumed. The Boolean says whether to decode again forced.
     */
    fun routePartner(rawLang: String, text: String, partner: Lang): Pair<Lang, Boolean> =
        when (val l = normalize(rawLang)) {
            "ar" -> Lang.AR to false
            "en" -> Lang.EN to false
            else -> when {
                hasArabicScript(text) || l in arabicLike -> Lang.AR
                l == "tr" || l == "az" -> if (partner == Lang.TR) Lang.AR else partner
                else -> Lang.EN
            } to true
        }

    // Phrases Whisper is known to invent from silence or noise (subtitle credits and the like).
    private val junkContains = listOf(
        "altyazı m.k", "altyazı: m.k", "abone ol", "izlediğiniz için teşekkür",
        "اشتركوا في القناة", "اشترك في القناة", "ترجمة نانسي", "نانسي قنقر",
        "subtitles by", "amara.org", "thanks for watching", "thank you for watching",
    )

    fun isJunk(text: String): Boolean {
        val t = text.trim()
        if (t.count { it.isLetter() } < 2) return true
        val lower = t.lowercase(Locale.ROOT)
        return junkContains.any { lower.contains(it) }
    }
}
