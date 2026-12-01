package com.orcun.tercuman

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioRingTest {

    private fun ramp(from: Int, n: Int) = FloatArray(n) { (from + it).toFloat() }

    @Test fun keepsTheMostRecentSamples() {
        val r = AudioRing(capacity = 8)
        r.write(ramp(0, 5), 5)
        r.write(ramp(5, 5), 5) // 0..9 written, ring holds 2..9
        assertEquals(10L, r.written)
        assertArrayEquals(ramp(6, 3), r.read(fromIndex = 6, count = 3), 0f)
    }

    @Test fun readClampsToWhatIsStillHeld() {
        val r = AudioRing(capacity = 8)
        r.write(ramp(0, 10), 10)
        // 0 and 1 are overwritten: only 2..4 come back.
        assertArrayEquals(ramp(2, 3), r.read(fromIndex = 0, count = 5), 0f)
    }

    @Test fun clearForgetsEverything() {
        val r = AudioRing(capacity = 8)
        r.write(ramp(0, 4), 4)
        r.clear()
        assertEquals(0L, r.written)
        assertEquals(0, r.read(0, 4).size)
    }

    @Test fun preRollIsTheAudioJustBeforeTheSegment() {
        // VAD start 1000 (samples since reset); 300 samples of pre-roll wanted.
        val r = AudioRing(capacity = 5_000)
        r.write(ramp(0, 3_000), 3_000)
        val seg = ramp(1_000, 500)
        val out = PreRoll.prepend(r, segmentStart = 1_000, segment = seg, preRoll = 300)
        assertArrayEquals(ramp(700, 800), out, 0f)
    }

    @Test fun preRollNeverReachesBeforeTheMicOpened() {
        val r = AudioRing(capacity = 5_000)
        r.write(ramp(0, 3_000), 3_000)
        val out = PreRoll.prepend(r, segmentStart = 100, segment = ramp(100, 50), preRoll = 300)
        assertArrayEquals(ramp(0, 150), out, 0f)
    }
}
