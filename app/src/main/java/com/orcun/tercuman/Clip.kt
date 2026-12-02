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

    /**
     * Rough signal-to-noise ratio of a clip in dB: loud 30 ms frames (90th percentile energy) against quiet ones
     * (20th percentile). A push-to-talk clip has pauses around the words, so the quiet frames are mostly noise.
     */
    fun snrDb(x: FloatArray): Double {
        val frame = SAMPLE_RATE * 3 / 100
        val n = x.size / frame
        if (n < 5) return 0.0
        val e = DoubleArray(n) { f -> var s = 0.0; for (i in f * frame until (f + 1) * frame) s += x[i] * x[i]; s / frame + 1e-12 }
        e.sort()
        val loud = e[(0.9 * (n - 1)).toInt()]
        val quiet = e[(0.2 * (n - 1)).toInt()]
        return 10 * kotlin.math.log10(loud / quiet)
    }

    /**
     * Filter mix for a clip from its estimated SNR ([snrDb]): more filter in heavy noise, little in quiet. Chosen on
     * the desktop sweep (#24, 28 sentences, street and babble noise at 0 to 30 dB): mean CER 0.311 against 0.322 for
     * a fixed 50/50 mix. Small, and fitted on the same clips, so it is a sensible default rather than a proven win.
     */
    fun adaptiveMix(snrDb: Double): Float = if (snrDb >= 15.0) 0.3f else 0.7f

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
