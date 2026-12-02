package com.orcun.tercuman

import java.util.Locale

/** The "⏱" line under the status after each turn: where the time went, so slow steps are visible. Pure. */
object Timing {
    private fun sec(ms: Long) = String.format(Locale.ROOT, "%.1f", ms / 1000.0).replace('.', ',')

    /** [asrMs] null for typed text; [totalMs] from the start of processing until the translation is ready to read. */
    fun line(asrMs: Long?, translateMs: Long, totalMs: Long): String = buildString {
        append("⏱ ")
        if (asrMs != null) append("tanıma ${sec(asrMs)} sn · ")
        append("çeviri ${sec(translateMs)} sn · toplam ${sec(totalMs)} sn")
    }
}
