package com.orcun.tercuman

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Downloads the speech models once into app storage. */
class ModelStore(root: File) {

    private class Remote(val dir: File, val base: String, val files: List<Pair<String, Long>>)

    private val whisperDir = File(root, "whisper-small")
    private val arabicDir = File(root, "moonshine-base-ar")
    private val supertonicDir = File(root, "supertonic-3")

    private val remotes = listOf(
        Remote(
            whisperDir, "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/",
            listOf("small-tokens.txt" to 816_730L, "small-encoder.int8.onnx" to 112_442_483L, "small-decoder.int8.onnx" to 262_226_114L),
        ),
        // Arabic-only Moonshine (Moonshine Community License: free for non-commercial use).
        Remote(
            arabicDir, "https://huggingface.co/csukuangfj2/sherpa-onnx-moonshine-base-ar-quantized-2026-02-27/resolve/main/",
            listOf("tokens.txt" to 549_350L, "encoder_model.ort" to 31_326_824L, "decoder_model_merged.ort" to 109_424_552L),
        ),
        // Supertonic 3 text-to-speech (MIT): Turkish, Arabic and English in one model.
        Remote(
            supertonicDir, "https://huggingface.co/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/main/",
            listOf(
                "tts.json" to 8_253L, "unicode_indexer.bin" to 262_144L, "voice.bin" to 517_168L,
                "duration_predictor.int8.onnx" to 3_700_147L, "text_encoder.int8.onnx" to 36_416_150L,
                "vector_estimator.int8.onnx" to 78_400_833L, "vocoder.int8.onnx" to 25_991_073L,
            ),
        ),
    )

    val whisperEncoder get() = File(whisperDir, "small-encoder.int8.onnx").path
    val whisperDecoder get() = File(whisperDir, "small-decoder.int8.onnx").path
    val whisperTokens get() = File(whisperDir, "small-tokens.txt").path
    val arabicEncoder get() = File(arabicDir, "encoder_model.ort").path
    val arabicDecoder get() = File(arabicDir, "decoder_model_merged.ort").path
    val arabicTokens get() = File(arabicDir, "tokens.txt").path

    val stDurationPredictor get() = File(supertonicDir, "duration_predictor.int8.onnx").path
    val stTextEncoder get() = File(supertonicDir, "text_encoder.int8.onnx").path
    val stVectorEstimator get() = File(supertonicDir, "vector_estimator.int8.onnx").path
    val stVocoder get() = File(supertonicDir, "vocoder.int8.onnx").path
    val stTtsJson get() = File(supertonicDir, "tts.json").path
    val stUnicodeIndexer get() = File(supertonicDir, "unicode_indexer.bin").path
    val stVoiceStyle get() = File(supertonicDir, "voice.bin").path

    private fun complete(f: File, size: Long) = f.exists() && f.length() == size

    fun isReady(): Boolean = remotes.all { r -> r.files.all { (name, size) -> complete(File(r.dir, name), size) } }

    /** Blocking; call from a background thread. [progress] gets 0..100 over all files. */
    fun download(progress: (Int) -> Unit) {
        val total = remotes.sumOf { r -> r.files.sumOf { it.second } }
        var done = 0L
        var lastPct = -1
        fun report() {
            val pct = (done * 100 / total).toInt().coerceAtMost(99)
            if (pct != lastPct) { lastPct = pct; progress(pct) }
        }
        for (r in remotes) {
            r.dir.mkdirs()
            for ((name, size) in r.files) {
                val target = File(r.dir, name)
                if (complete(target, size)) { done += size; report(); continue }
                val part = File(r.dir, "$name.part")
                val before = done
                var attempt = 0
                while (true) {
                    attempt++
                    done = before
                    part.delete()
                    try {
                        fetch(r.base + name, part) { n -> done += n; report() }
                        if (part.length() != size) error("Eksik indirildi: $name (${part.length()} / $size bayt)")
                        break
                    } catch (e: Exception) {
                        if (attempt >= 3) throw e
                        Thread.sleep(2000L * attempt) // flaky Wi-Fi: try again
                    }
                }
                target.delete()
                if (!part.renameTo(target)) error("Dosya kaydedilemedi: $name")
            }
        }
        progress(100)
    }

    private fun fetch(url: String, to: File, onBytes: (Int) -> Unit) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        try {
            if (conn.responseCode !in 200..299) error("İndirme hatası ${to.name}: HTTP ${conn.responseCode}")
            conn.inputStream.use { input ->
                to.outputStream().use { out ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        onBytes(n)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}
