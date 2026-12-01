package com.orcun.tercuman

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipTest {

    @Test fun blendMixesFilteredAndRaw() {
        val raw = floatArrayOf(1f, 1f, 1f)
        val filtered = floatArrayOf(0f, 0f, 0f)
        assertArrayEquals(floatArrayOf(0.5f, 0.5f, 0.5f), Clip.blend(raw, filtered, mix = 0.5f), 1e-6f)
    }

    @Test fun blendKeepsTheRawLengthWhenTheFilterReturnsFewerSamples() {
        val out = Clip.blend(floatArrayOf(1f, 1f, 1f, 1f), floatArrayOf(0f, 0f), mix = 0.5f)
        assertArrayEquals(floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f), out, 1e-6f)
    }

    @Test fun mixZeroIsTheRawClipAndMixOneIsTheFilteredClip() {
        val raw = floatArrayOf(0.2f, -0.4f)
        val filtered = floatArrayOf(0.1f, 0.1f)
        assertArrayEquals(raw, Clip.blend(raw, filtered, 0f), 1e-6f)
        assertArrayEquals(filtered, Clip.blend(raw, filtered, 1f), 1e-6f)
    }

    @Test fun aTapIsTooShortToTranscribe() {
        assertTrue(Clip.tooShort(FloatArray(Clip.SAMPLE_RATE / 10)))
        assertFalse(Clip.tooShort(FloatArray(Clip.SAMPLE_RATE)))
    }

    @Test fun tailCountsDownOnlyAfterRelease() {
        val t = Clip.Tail(samples = 1_000)
        assertFalse(t.done(holding = true, read = 600))
        assertFalse(t.done(holding = false, read = 600))
        assertTrue(t.done(holding = false, read = 600))
    }

    @Test fun pressingAgainDuringTheTailKeepsRecording() {
        val t = Clip.Tail(samples = 1_000)
        assertFalse(t.done(holding = false, read = 900))
        assertFalse(t.done(holding = true, read = 900)) // pressed again: tail starts over at the next release
        assertFalse(t.done(holding = false, read = 900))
        assertTrue(t.done(holding = false, read = 900))
    }

    @Test fun maxLengthMatchesWhispersWindow() = assertEquals(28 * Clip.SAMPLE_RATE, Clip.MAX_SAMPLES)
}
