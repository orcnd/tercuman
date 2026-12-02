package com.orcun.tercuman

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipTest {
    private val SR = Clip.SAMPLE_RATE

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

    @Test fun levelIsZeroForSilenceAndOneAtFullScale() {
        assertEquals(0f, Clip.level(ShortArray(512), 512), 1e-6f)
        assertEquals(1f, Clip.level(ShortArray(512) { Short.MAX_VALUE }, 512), 0.01f)
        // -20 dBFS sits two thirds of the way up the meter.
        val tenth = (32768 * 0.1).toInt().toShort()
        assertEquals(2f / 3, Clip.level(ShortArray(512) { tenth }, 512), 0.01f)
    }

    @Test fun snrEstimateSeparatesQuietFromNoisyClips() {
        val rng = java.util.Random(1)
        val speech = FloatArray(SR) { i -> if (i in SR / 4 until SR * 3 / 4) (kotlin.math.sin(i * 0.05) * 0.3).toFloat() else 0f }
        fun withNoise(level: Double) = FloatArray(SR) { speech[it] + (rng.nextGaussian() * level).toFloat() }
        val clean = Clip.snrDb(withNoise(0.001))
        val noisy = Clip.snrDb(withNoise(0.1))
        assertTrue("clean $clean", clean > 30)
        assertTrue("noisy $noisy", noisy < 10)
        assertEquals(0.0, Clip.snrDb(FloatArray(100)), 1e-9)
    }

    @Test fun moreFilterInHeavyNoise() {
        assertEquals(0.3f, Clip.adaptiveMix(30.0), 1e-6f)
        assertEquals(0.7f, Clip.adaptiveMix(8.0), 1e-6f)
    }

    @Test fun maxLengthMatchesWhispersWindow() = assertEquals(28 * Clip.SAMPLE_RATE, Clip.MAX_SAMPLES)
}
