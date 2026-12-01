package com.orcun.tercuman

import android.annotation.SuppressLint
import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig

/**
 * Records the microphone continuously and cuts it into utterances with Silero VAD.
 * While [muted] is true (the phone itself is speaking) the audio is thrown away.
 */
class Listener(
    assets: AssetManager,
    private val onUtterance: (FloatArray) -> Unit,
    private val onSpeaking: (Boolean) -> Unit,
) {
    @Volatile var muted = false
    @Volatile private var running = false
    private var thread: Thread? = null

    private val vad = Vad(
        assetManager = assets,
        config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = "silero_vad_v5.onnx",
                threshold = 0.5f,
                minSilenceDuration = 0.7f, // pause that ends a sentence
                minSpeechDuration = 0.3f,
                windowSize = 512,
                maxSpeechDuration = 20f,
            ),
            sampleRate = SAMPLE_RATE,
            numThreads = 1,
        ),
    )

    val isRunning get() = running

    @SuppressLint("MissingPermission") // checked by the caller
    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "listener").also { it.start() }
    }

    fun stop() {
        running = false
        thread?.join(1500)
        thread = null
    }

    @SuppressLint("MissingPermission")
    private fun loop() {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, WINDOW * 2 * 4),
        )
        val shorts = ShortArray(WINDOW)
        val floats = FloatArray(WINDOW)
        var wasMuted = false
        var wasSpeech = false
        try {
            record.startRecording()
            vad.reset()
            while (running) {
                val n = record.read(shorts, 0, WINDOW)
                if (n <= 0) continue
                if (muted) { wasMuted = true; continue }
                if (wasMuted) { vad.reset(); wasMuted = false }
                for (i in 0 until n) floats[i] = shorts[i] / 32768f
                vad.acceptWaveform(if (n == WINDOW) floats else floats.copyOf(n))
                val speech = vad.isSpeechDetected()
                if (speech != wasSpeech) { wasSpeech = speech; onSpeaking(speech) }
                drain()
            }
            vad.flush()
            drain()
        } finally {
            if (wasSpeech) onSpeaking(false)
            record.stop()
            record.release()
        }
    }

    private fun drain() {
        while (!vad.empty()) {
            val samples = vad.front().samples
            vad.pop()
            onUtterance(samples)
        }
    }

    fun release() = vad.release()

    companion object {
        const val SAMPLE_RATE = 16000
        const val WINDOW = 512
    }
}
