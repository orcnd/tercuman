package com.orcun.tercuman

/** Screen rules: stay awake during a conversation, and the high contrast palette for bright sun. Pure. */
object Screen {

    /** The screen stays on this long after the last talk, translation or tap, then may sleep as usual. */
    const val AWAKE_MS = 3 * 60_000L

    fun stayAwake(lastActivityMs: Long, nowMs: Long) = nowMs - lastActivityMs < AWAKE_MS

    /** Backgrounds of the two halves and the text colour, as ARGB. */
    data class Palette(val trBg: Int, val partnerBg: Int, val ink: Int)

    /** Normal: soft tints that tell the halves apart. High contrast: pure white and black, readable in sunlight. */
    fun palette(highContrast: Boolean) =
        if (highContrast) Palette(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt())
        else Palette(0xFFFFF7F0.toInt(), 0xFFEEF6F3.toInt(), 0xFF1B1B1B.toInt())
}
