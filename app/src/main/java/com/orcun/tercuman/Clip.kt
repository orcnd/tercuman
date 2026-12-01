package com.orcun.tercuman

/** Pure helpers for a push-to-talk clip: length limits, the tail after release and the noise filter mix. */
object Clip {
    const val SAMPLE_RATE = 16000

    /** Whisper sees at most 30 s; keep a little room for its padding. */
    const val MAX_SAMPLES = 28 * SAMPLE_RATE

    /** People let go of the button while the last syllable is still in the air: keep recording this long. */
    const val TAIL_SAMPLES = SAMPLE_RATE * 3 / 10

    /** Shorter than this is an accidental tap, not speech. */
    private const val MIN_SAMPLES = SAMPLE_RATE * 3 / 10

    fun tooShort(samples: FloatArray) = samples.size < MIN_SAMPLES

    /** Loudness of a mic window for the level meter: -60 dBFS (or quieter) = 0, full scale = 1. */
    fun level(window: ShortArray, n: Int): Float {
        if (n <= 0) return 0f
        var sum = 0.0
        for (i in 0 until n) { val v = window[i] / 32768.0; sum += v * v }
        val db = 10 * kotlin.math.log10(sum / n + 1e-12)
        return ((db + 60) / 60).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Mixes the noise filter's output with the raw clip. On the desktop check (#24, 7 sentences, street and babble
     * noise) the filtered clip alone made Whisper worse, a 50/50 mix made it better in street noise and no worse in
     * babble. [mix] 0 = raw only, 1 = filtered only. The result always has the raw clip's length.
     */
    fun blend(raw: FloatArray, filtered: FloatArray, mix: Float): FloatArray =
        FloatArray(raw.size) { i -> (1 - mix) * raw[i] + mix * (if (i < filtered.size) filtered[i] else 0f) }

    /** Counts the tail after release; pressing again before it runs out continues the same clip. */
    class Tail(private val samples: Int = TAIL_SAMPLES) {
        private var left = samples

        /** Call after each read of [read] samples; true when recording should stop. */
        fun done(holding: Boolean, read: Int): Boolean {
            if (holding) { left = samples; return false }
            left -= read
            return left <= 0
        }
    }
}
