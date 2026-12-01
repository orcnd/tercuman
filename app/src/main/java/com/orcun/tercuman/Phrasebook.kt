package com.orcun.tercuman

/** Ready phrases for noise or a hurry (#4): shipped as `assets/phrasebook.tsv`, no translation needed. Pure. */
object Phrasebook {

    data class Phrase(val category: String, val tr: String, val ar: String, val en: String) {
        fun text(lang: Lang) = when (lang) { Lang.TR -> tr; Lang.AR -> ar; Lang.EN -> en }
    }

    /** Rows of category, Turkish, Arabic, English separated by tabs; `#` lines and broken rows are skipped. */
    fun parse(tsv: String): List<Phrase> = tsv.lineSequence()
        .map { it.trimEnd('\r') }
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { it.split('\t') }
        .filter { it.size == 4 && it.all(String::isNotBlank) }
        .map { Phrase(it[0].trim(), it[1].trim(), it[2].trim(), it[3].trim()) }
        .toList()

    /** Categories in file order. */
    fun categories(phrases: List<Phrase>): List<String> = phrases.map { it.category }.distinct()
}
