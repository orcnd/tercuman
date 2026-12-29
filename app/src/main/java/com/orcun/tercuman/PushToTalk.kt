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
class PushToTalk(private val onClip: (FloatArray, Side) -> Unit, private val onLevel: (Float) -> Unit = {}) {

    @Volatile private var holding = false
    @Volatile private var finishing = false
    /** Whose button the current clip belongs to; fixed for the whole clip. */
    @Volatile private var side = Side.ANY
    private var thread: Thread? = null

    val isRecording get() = thread?.isAlive == true

    @SuppressLint("MissingPermission") // checked by the caller
    fun press(s: Side) {
        val t = thread
        if (t != null && t.isAlive) {
            // The same speaker pressing again during the tail continues the clip.
            if (!finishing && s == side) { holding = true; return }
            // Another speaker, or the clip is closing: let the old clip end with its own side first.
            holding = false
            t.join(1_000)
        }
        side = s
        holding = true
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
        val clipSide = side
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
        onClip(clip.copyOf(size), clipSide)
    }

    private companion object {
        const val WINDOW = 512
        const val TAG = "Tercuman"
    }
}
