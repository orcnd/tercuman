package com.orcun.tercuman

import org.junit.Assert.assertArrayEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavTest {

    /** Builds a minimal 16-bit mono WAV, optionally with an extra chunk before "data". */
    private fun wav(samples: ShortArray, extraChunk: Boolean = false): ByteArray {
        val data = samples.size * 2
        val extra = if (extraChunk) 8 + 4 else 0
        val b = ByteBuffer.allocate(12 + 24 + extra + 8 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(4 + 24 + extra + 8 + data).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(16_000).putInt(32_000).putShort(2).putShort(16)
        if (extraChunk) b.put("LIST".toByteArray()).putInt(4).put("INFO".toByteArray())
        b.put("data".toByteArray()).putInt(data)
        samples.forEach { b.putShort(it) }
        return b.array()
    }

    @Test fun readsSamplesAsFloats() {
        val out = Wav.readPcm16(wav(shortArrayOf(0, 16384, -32768)))
        assertArrayEquals(floatArrayOf(0f, 0.5f, -1f), out, 1e-6f)
    }

    @Test fun skipsChunksBeforeData() {
        val out = Wav.readPcm16(wav(shortArrayOf(16384), extraChunk = true))
        assertArrayEquals(floatArrayOf(0.5f), out, 1e-6f)
    }

    @Test(expected = IllegalStateException::class)
    fun missingDataChunkThrows() {
        Wav.readPcm16(ByteArray(12))
    }

    @Test fun encodeThenReadRoundTrips() {
        val x = floatArrayOf(0f, 0.25f, -0.5f, 0.999f)
        assertArrayEquals(x, Wav.readPcm16(Wav.encodePcm16(x, 16_000)), 1e-4f)
    }
}
