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
}
