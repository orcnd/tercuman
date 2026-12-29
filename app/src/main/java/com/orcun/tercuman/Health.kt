package com.orcun.tercuman

/**
 * Notices when the phone runs the models far below their normal speed. On the S20 FE a 3 s clip is heard in about
 * 2 s; with the screen off (the app moves to the little cores, cpuset /background) it took 14 to 150 s, and nothing
 * on screen said why. Low free memory is the other suspect, so it gets its own warning; that link is not measured
 * yet. Pure: the caller reads the numbers from ActivityManager and the pipeline.
 */
object Health {

    /** Below this much free memory the models start to be swapped out (the app itself uses about 1.5 GB). */
    const val LOW_MB = 1024L

    const val SLOW_TEXT = "🐢 Telefon yavaşladı. Arkadaki uygulamaları kapatın ya da Tercüman'ı yeniden açın."

    fun memoryWarning(availMb: Long, lowMemory: Boolean): String? =
        if (lowMemory || availMb < LOW_MB) "⚠️ Telefonun belleği az ($availMb MB boş). Arkadaki uygulamaları kapatın, yoksa çeviri yavaşlar."
        else null

    /** Whisper normally needs about half the clip's length (1.7 s for 3.2 s); twice the length means swapping. */
    fun slow(clipMs: Long, asrMs: Long): Boolean = asrMs > 4_000 && asrMs > clipMs * 2
}
