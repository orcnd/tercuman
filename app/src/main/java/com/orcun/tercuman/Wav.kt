package com.orcun.tercuman

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads 16-bit PCM WAV data (used by the debug hook that feeds test sentences as if from the microphone). */
object Wav {
    /** Samples of the "data" chunk as floats in [-1, 1]. The caller must supply 16 kHz mono audio. */
    fun readPcm16(bytes: ByteArray): FloatArray {
        var p = 12 // after "RIFF" <size> "WAVE"
        while (p + 8 <= bytes.size) {
            val id = String(bytes, p, 4, Charsets.US_ASCII)
            val len = ByteBuffer.wrap(bytes, p + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data") {
                val buf = ByteBuffer.wrap(bytes, p + 8, minOf(len, bytes.size - p - 8)).order(ByteOrder.LITTLE_ENDIAN)
                return FloatArray(buf.remaining() / 2) { buf.short / 32768f }
            }
            p += 8 + len + (len and 1) // chunks are padded to an even size
        }
        error("no WAV data chunk")
    }

    /** 16-bit mono PCM WAV file bytes for [samples] in [-1, 1] (clipped). */
    fun encodePcm16(samples: FloatArray, sampleRate: Int): ByteArray {
        val data = samples.size * 2
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray(Charsets.US_ASCII)).putInt(36 + data).put("WAVE".toByteArray(Charsets.US_ASCII))
        b.put("fmt ".toByteArray(Charsets.US_ASCII)).putInt(16).putShort(1).putShort(1)
            .putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
        b.put("data".toByteArray(Charsets.US_ASCII)).putInt(data)
        for (x in samples) b.putShort((x.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
        return b.array()
    }
}
