package com.orcun.tercuman

import android.content.res.AssetManager
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiser
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserConfig
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserGtcrnModelConfig
import com.k2fsa.sherpa.onnx.OfflineSpeechDenoiserModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig

/**
 * Prepares a push-to-talk clip for recognition: GTCRN noise filter mixed with the raw clip (see [Clip.blend]), then
 * Silero VAD only to check that the clip holds speech at all (Whisper invents text from silence). The clip is
 * never cut. If the filter fails the raw clip is used. Not thread-safe: use from the recognition thread.
 */
class CleanAudio(assets: AssetManager) {

    class Result(val samples: FloatArray, val hasSpeech: Boolean, val filterMs: Long, val mix: Float, val snrDb: Double)

    /** null = choose per clip from its noise ([Clip.adaptiveMix]); 0..1 = fixed (debug `--ef denoise`). */
    @Volatile var mix: Float? = null

    private val denoiser = runCatching {
        OfflineSpeechDenoiser(
            assets,
            OfflineSpeechDenoiserConfig(
                OfflineSpeechDenoiserModelConfig(gtcrn = OfflineSpeechDenoiserGtcrnModelConfig(DENOISER_MODEL), numThreads = 1),
            ),
        )
    }.onFailure { Log.e(TAG, "noise filter unavailable, using raw audio", it) }.getOrNull()

    private val vad = Vad(
        assetManager = assets,
        config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = VAD_MODEL, threshold = 0.5f, minSilenceDuration = 0.5f, minSpeechDuration = 0.25f,
                windowSize = WINDOW, maxSpeechDuration = 30f,
            ),
            sampleRate = Clip.SAMPLE_RATE,
            numThreads = 1,
        ),
    )

    fun prepare(raw: FloatArray): Result {
        val t0 = System.currentTimeMillis()
        val snr = Clip.snrDb(raw)
        val m = mix ?: Clip.adaptiveMix(snr)
        val d = denoiser
        val samples = if (d == null || m <= 0f) raw else runCatching {
            Clip.blend(raw, d.run(raw, Clip.SAMPLE_RATE).samples, m)
        }.onFailure { Log.e(TAG, "noise filter failed, using raw audio", it) }.getOrDefault(raw)
        val filterMs = System.currentTimeMillis() - t0
        return Result(samples, hasSpeech(samples), filterMs, m, snr)
    }

    private fun hasSpeech(samples: FloatArray): Boolean {
        vad.reset()
        var i = 0
        while (i + WINDOW <= samples.size) {
            vad.acceptWaveform(samples.copyOfRange(i, i + WINDOW))
            if (vad.isSpeechDetected() || !vad.empty()) return true
            i += WINDOW
        }
        vad.flush()
        return !vad.empty()
    }

    fun release() { denoiser?.release(); vad.release() }

    companion object {
        /** GTCRN (MIT), https://github.com/Xiaobin-Rong/gtcrn, ONNX export from sherpa-onnx speech-enhancement-models. */
        const val DENOISER_MODEL = "gtcrn_simple.onnx"
        /** Silero VAD v6.3 (MIT), https://github.com/snakers4/silero-vad/releases/tag/v6.3 */
        const val VAD_MODEL = "silero_vad_v6.onnx"
        private const val WINDOW = 512
        private const val TAG = "Tercuman"
    }
}
