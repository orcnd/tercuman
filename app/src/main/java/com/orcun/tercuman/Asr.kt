package com.orcun.tercuman

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig

data class Heard(val text: String, val lang: Lang, val millis: Long)

/**
 * Speech-to-text with automatic TR/AR/EN detection.
 * Whisper small detects the language and writes Turkish and English; Arabic is re-transcribed by an
 * Arabic-only Moonshine model, which handles Gulf phrasing better and takes ~0.1 s.
 * Not thread-safe: use from one thread.
 */
class Asr(private val models: ModelStore) {

    private fun whisperConfig(language: String) = OfflineRecognizerConfig(
        featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
        modelConfig = OfflineModelConfig(
            whisper = OfflineWhisperModelConfig(
                encoder = models.whisperEncoder,
                decoder = models.whisperDecoder,
                language = language, // "" = detect automatically
                task = "transcribe",
            ),
            tokens = models.whisperTokens,
            numThreads = 4,
        ),
        decodingMethod = "greedy_search",
    )

    private val auto = whisperConfig("")
    private val whisper = OfflineRecognizer(config = auto)
    private var whisperLang = ""

    private val arabic = OfflineRecognizer(
        config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = OfflineModelConfig(
                moonshine = OfflineMoonshineModelConfig(
                    encoder = models.arabicEncoder,
                    mergedDecoder = models.arabicDecoder,
                ),
                tokens = models.arabicTokens,
                numThreads = 4,
            ),
            decodingMethod = "greedy_search",
        ),
    )

    private fun run(r: OfflineRecognizer, samples: FloatArray, whisper: Boolean = false): Pair<String, String> {
        val stream = r.createStream()
        try {
            // sherpa-onnx stops Whisper at 6 tokens per second of audio by default, which cut the end off fast
            // Turkish sentences (3 of 3 on the desktop check, #25). Silence never gets here (VAD check first).
            if (whisper) stream.setOption("max_tokens_per_second", MAX_TOKENS_PER_SECOND)
            stream.acceptWaveform(samples, 16000)
            r.decode(stream)
            val res = r.getResult(stream)
            return res.text.trim() to res.lang
        } finally {
            stream.release()
        }
    }

    private fun runWhisper(samples: FloatArray, language: String): Pair<String, String> {
        if (language != whisperLang) {
            whisper.setConfig(if (language.isEmpty()) auto else whisperConfig(language))
            whisperLang = language
        }
        return run(whisper, samples, whisper = true)
    }

    /**
     * [forced] null means detect the language; [partner] breaks ties for Latin text. [partnerOnly] (the partner's
     * talk button) limits detection to AR and EN.
     */
    fun transcribe(samples: FloatArray, forced: Lang?, partner: Lang, partnerOnly: Boolean = false): Heard {
        val t0 = System.currentTimeMillis()
        val lang: Lang
        var text: String
        if (forced != null) {
            lang = forced
            text = if (forced == Lang.AR) "" else runWhisper(samples, forced.code).first
        } else {
            val (t, rawLang) = runWhisper(samples, "")
            val (l, redo) = if (partnerOnly) LangRouting.routePartner(rawLang, t, partner) else LangRouting.route(rawLang, t, partner)
            lang = l
            text = if (redo && l != Lang.AR) runWhisper(samples, l.code).first else t
        }
        if (lang == Lang.AR) {
            val moon = run(arabic, samples).first
            if (moon.isNotBlank()) text = moon else if (text.isBlank()) text = runWhisper(samples, "ar").first
        }
        return Heard(text, lang, System.currentTimeMillis() - t0)
    }

    fun release() { whisper.release(); arabic.release() }

    private companion object { const val MAX_TOKENS_PER_SECOND = "15" }
}
