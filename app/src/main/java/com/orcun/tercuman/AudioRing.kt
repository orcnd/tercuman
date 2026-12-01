package com.orcun.tercuman

/**
 * Fixed-size history of the samples given to the VAD since the mic (re)opened. Indexes count from that moment,
 * the same way sherpa-onnx counts segment starts after `Vad.reset()`. Not thread-safe; used by the listener thread.
 */
class AudioRing(private val capacity: Int) {
    private val buf = FloatArray(capacity)

    /** Samples written since the last [clear]. */
    var written = 0L
        private set

    fun write(samples: FloatArray, n: Int) {
        for (i in 0 until n) buf[((written + i) % capacity).toInt()] = samples[i]
        written += n
    }

    /** Up to [count] samples starting at [fromIndex], clamped to what is still held. */
    fun read(fromIndex: Long, count: Int): FloatArray {
        val start = maxOf(fromIndex, written - capacity, 0L)
        val end = minOf(fromIndex + count, written)
        if (end <= start) return FloatArray(0)
        return FloatArray((end - start).toInt()) { buf[((start + it) % capacity).toInt()] }
    }

    fun clear() { written = 0 }
}

/** Puts the audio just before a VAD segment in front of it, so a word whose onset the VAD saw late stays whole. */
object PreRoll {
    /** [segmentStart] is the VAD's start index (samples since the mic opened); [preRoll] in samples. */
    fun prepend(ring: AudioRing, segmentStart: Long, segment: FloatArray, preRoll: Int): FloatArray {
        val from = maxOf(0L, segmentStart - preRoll)
        val before = ring.read(from, (segmentStart - from).toInt())
        return before + segment
    }
}
