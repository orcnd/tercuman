package com.orcun.tercuman

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig

/**
 * Natural offline speech with Supertonic 3 (one model for Turkish, Arabic and English).
 * Audio is played while it is generated, so speech starts after the first chunk.
 * Blocking; call from one background thread.
 */
class NeuralVoice(models: ModelStore) {

    private val tts = OfflineTts(
        config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                supertonic = OfflineTtsSupertonicModelConfig(
                    durationPredictor = models.stDurationPredictor,
                    textEncoder = models.stTextEncoder,
                    vectorEstimator = models.stVectorEstimator,
                    vocoder = models.stVocoder,
                    ttsJson = models.stTtsJson,
                    unicodeIndexer = models.stUnicodeIndexer,
                    voiceStyle = models.stVoiceStyle,
                ),
                numThreads = 4,
            ),
        ),
    )

    @Volatile private var stopped = false

    fun stop() { stopped = true }

    /** Speaks [text]; returns when playback has finished or [stop] was called. */
    fun speak(text: String, lang: Lang, speaker: Int, steps: Int = STEPS, cancelled: () -> Boolean = { false }) {
        stopped = false
        // [stop] only cuts what is playing now; [cancelled] also covers a call that was still queued when the
        // talk button was pressed, so it never starts into an open mic.
        val halt = { stopped || cancelled() }
        if (halt()) return
        val rate = tts.sampleRate()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT), rate * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        var frames = 0
        val t0 = System.currentTimeMillis()
        var firstChunkMs = -1L
        try {
            track.play()
            val cfg = GenerationConfig(sid = speaker, speed = 1.0f, numSteps = steps, extra = mapOf("lang" to lang.code))
            tts.generateWithConfigAndCallback(text, cfg) { chunk ->
                if (firstChunkMs < 0) firstChunkMs = System.currentTimeMillis() - t0
                if (!halt()) {
                    track.write(chunk, 0, chunk.size, AudioTrack.WRITE_BLOCKING)
                    frames += chunk.size
                }
                if (halt()) 0 else 1
            }
            val genMs = System.currentTimeMillis() - t0
            Log.i("Tercuman", "neural tts ${lang.code}: ${frames * 1000L / rate} ms audio, first chunk $firstChunkMs ms, generated in $genMs ms")
            // Wait until the buffered audio has been played.
            while (!halt() && track.playbackHeadPosition < frames) Thread.sleep(30)
        } finally {
            // stop() alone would still play what is buffered (up to 1 s); pause and flush cut it off at once.
            if (halt()) runCatching { track.pause(); track.flush() }
            runCatching { track.stop() }
            track.release()
        }
    }

    /** The whole sentence as samples, without playing it (offline self-test). */
    fun generate(text: String, lang: Lang, speaker: Int): Pair<FloatArray, Int> {
        val a = tts.generateWithConfig(text, GenerationConfig(sid = speaker, speed = 1.0f, numSteps = STEPS, extra = mapOf("lang" to lang.code)))
        return a.samples to a.sampleRate
    }

    /** Runs one short generation so the first real sentence does not pay the start-up cost. */
    fun warmUp() {
        val t0 = System.currentTimeMillis()
        for (l in Lang.entries) {
            tts.generateWithConfig("Merhaba.", GenerationConfig(sid = FEMALE, speed = 1.0f, numSteps = STEPS, extra = mapOf("lang" to l.code)))
        }
        Log.i("Tercuman", "neural tts warm-up ${System.currentTimeMillis() - t0} ms")
    }

    fun release() = tts.release()

    companion object {
        const val FEMALE = 5 // F1
        const val MALE = 0 // M1
        /** Flow-matching steps: fewer is faster, more is smoother. */
        const val STEPS = 4
    }
}
