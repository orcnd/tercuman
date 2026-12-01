package com.orcun.tercuman

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log

/**
 * Records the microphone while the talk button is held. The mic opens on [press] and the whole clip, plus a short
 * tail after [release], goes to [onClip] in one piece: nothing is cut by a VAD, so the first word cannot be lost.
 */
class PushToTalk(private val onClip: (FloatArray) -> Unit, private val onLevel: (Float) -> Unit = {}) {

    @Volatile private var holding = false
    @Volatile private var finishing = false
    private var thread: Thread? = null

    val isRecording get() = thread?.isAlive == true

    @SuppressLint("MissingPermission") // checked by the caller
    fun press() {
        holding = true
        val t = thread
        if (t != null && t.isAlive) {
            if (!finishing) return // pressed again during the tail: the same clip continues
            t.join(500) // the last clip is being handed over; start a new one right after
        }
        finishing = false
        thread = Thread(::record, "push-to-talk").also { it.start() }
    }

    fun release() { holding = false }

    @SuppressLint("MissingPermission")
    private fun record() {
        val minBuf = AudioRecord.getMinBufferSize(Clip.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, Clip.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, WINDOW * 2 * 4),
        )
        val shorts = ShortArray(WINDOW)
        val clip = FloatArray(Clip.MAX_SAMPLES)
        var size = 0
        val tail = Clip.Tail()
        try {
            record.startRecording()
            while (size < clip.size) {
                val n = record.read(shorts, 0, minOf(WINDOW, clip.size - size))
                if (n < 0) { Log.w(TAG, "mic read failed: $n"); break }
                for (i in 0 until n) clip[size + i] = shorts[i] / 32768f
                size += n
                if (holding) onLevel(Clip.level(shorts, n))
                if (tail.done(holding, n)) break
            }
            finishing = true
            if (size == clip.size) Log.w(TAG, "clip hit the ${Clip.MAX_SAMPLES / Clip.SAMPLE_RATE} s limit")
        } finally {
            record.stop()
            record.release()
        }
        Log.i(TAG, "clip ${size * 1000L / Clip.SAMPLE_RATE} ms")
        onClip(clip.copyOf(size))
    }

    private companion object {
        const val WINDOW = 512
        const val TAG = "Tercuman"
    }
}
