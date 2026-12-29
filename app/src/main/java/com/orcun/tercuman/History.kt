package com.orcun.tercuman

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The conversation log, kept on the phone across restarts (`files/history.tsv`) and shareable as text.
 * One line per entry: time, language, kind, text with tabs and newlines escaped. Nothing leaves the phone unless
 * the owner shares it.
 */
class History(private val file: File, private val keep: Int = KEEP) {

    /** Size that triggers a trim; raised after each trim so long entries do not cause a rewrite on every add. */
    private var trimAt = keep * 400L

    data class Entry(val time: Long, val lang: Lang, val kind: Conversation.Kind, val text: String)

    fun load(): List<Entry> = runCatching { file.readLines().mapNotNull(::decode).takeLast(keep) }.getOrDefault(emptyList())

    fun add(e: Entry) {
        file.parentFile?.mkdirs()
        file.appendText(encode(e) + "\n")
        // Trim now and then so the file never grows without bound.
        if (file.length() > trimAt) {
            file.writeText(load().joinToString("") { encode(it) + "\n" })
            trimAt = maxOf(keep * 400L, file.length() * 2)
        }
    }

    fun clear() { file.delete() }

    companion object {
        const val KEEP = 200

        private fun esc(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")
        private fun unesc(s: String) = buildString {
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    append(when (s[i + 1]) { 't' -> '\t'; 'n' -> '\n'; 'r' -> '\r'; else -> s[i + 1] }); i += 2
                } else { append(c); i++ }
            }
        }

        fun encode(e: Entry) = "${e.time}\t${e.lang.code}\t${e.kind.name}\t${esc(e.text)}"

        fun decode(line: String): Entry? {
            val p = line.split('\t', limit = 4)
            if (p.size != 4) return null
            val lang = Lang.entries.firstOrNull { it.code == p[1] } ?: return null
            val kind = runCatching { Conversation.Kind.valueOf(p[2]) }.getOrNull() ?: return null
            return Entry(p[0].toLongOrNull() ?: return null, lang, kind, unesc(p[3]))
        }

        /** Plain text for sharing: time, who said what, and its translation. */
        fun render(entries: List<Entry>, locale: Locale = Locale.forLanguageTag("tr-TR")): String {
            val fmt = SimpleDateFormat("dd.MM HH:mm", locale)
            return entries.joinToString("\n") { e ->
                val mark = when (e.kind) {
                    Conversation.Kind.HEARD -> "🎤"; Conversation.Kind.TYPED -> "✍️"
                    Conversation.Kind.TRANSLATED -> "↪"; Conversation.Kind.PRICE -> ""
                }
                "${fmt.format(Date(e.time))} ${e.lang.code.uppercase()} " + (if (mark.isEmpty()) "" else "$mark ") + e.text
            }
        }
    }
}

/** Media volume check before the phone speaks (#6): the neural voice uses media volume, so muted sounds broken. */
object VolumeCheck {
    /** A Turkish warning when the media volume is off or under a fifth of the maximum, else null. */
    fun warning(volume: Int, max: Int): String? = when {
        max <= 0 -> null
        volume == 0 -> "🔇 Medya sesi kapalı, çeviri duyulmaz. Ses tuşuyla açın."
        volume * 5 < max -> "🔈 Medya sesi çok kısık, ses tuşuyla artırın."
        else -> null
    }
}
