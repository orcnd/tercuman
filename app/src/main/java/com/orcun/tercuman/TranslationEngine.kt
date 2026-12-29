package com.orcun.tercuman

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** One way of translating text between TR and AR/EN on the phone (ML Kit, an on-device LLM, Bergamot …). */
interface TranslationEngine {
    /** Short id used in logs and in the debug extra `--es engine <name>`. */
    val name: String
    suspend fun isReady(): Boolean
    /** One-time model download; may need the network. */
    suspend fun download()
    suspend fun translate(text: String, from: Lang, to: Lang): String
    fun close() {}
}

data class Translated(val text: String, val engine: String, val millis: Long, val fellBack: Boolean, val cached: Boolean = false)

/**
 * Tries engines in order and returns the first non-blank answer. Every engine but the last gets [timeoutMs], so a
 * slow or stuck engine falls back to the next one; the last engine gets [lastTimeoutMs] because nothing comes after it.
 */
class TranslationChain(
    engines: List<TranslationEngine>,
    private val timeoutMs: Long = 3_000,
    private val lastTimeoutMs: Long = 15_000,
    private val clock: () -> Long = System::currentTimeMillis,
    private val cacheSize: Int = 200,
) {
    /**
     * Recent answers by (first engine, direction, text): the same question ("Bu ne kadar?", a phrase, a correction
     * sent again) comes back at once. Only real answers are kept; keyed by the first engine so [prefer] takes effect.
     */
    private val cache = object : LinkedHashMap<String, Translated>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Translated>) = size > cacheSize
    }
    init { require(engines.isNotEmpty()) { "at least one translation engine" } }

    var engines: List<TranslationEngine> = engines
        private set

    val names: List<String> get() = engines.map { it.name }

    /** Moves the engine called [name] to the front. Returns false (and changes nothing) when there is none. */
    fun prefer(name: String): Boolean {
        val e = engines.firstOrNull { it.name == name } ?: return false
        engines = listOf(e) + (engines - e)
        return true
    }

    suspend fun isReady(): Boolean = engines.all { runCatching { it.isReady() }.getOrDefault(false) }

    suspend fun download() = engines.forEach { it.download() }

    /** [useCache] false always asks the engines (self-test, eval), so a broken engine cannot hide behind the cache. */
    suspend fun translate(text: String, from: Lang, to: Lang, useCache: Boolean = true): Translated {
        if (!useCache) return translateFresh(text, from, to)
        val key = "${engines.first().name}|${from.code}>${to.code}|${text.trim()}"
        synchronized(cache) { cache[key] }?.let { return it.copy(millis = 0, cached = true) }
        val fresh = translateFresh(text, from, to)
        // A fallback answer is not kept: next time the first engine gets its chance again.
        if (!fresh.fellBack) synchronized(cache) { cache[key] = fresh }
        return fresh
    }

    /**
     * Runs one short sentence through every direction so the engines load their models now, not during the first
     * real sentence (ML Kit takes about a second the first time). Errors are ignored and nothing is cached.
     */
    suspend fun warmUp(directions: List<Pair<Lang, Lang>>): List<String> = directions.map { (from, to) ->
        val t0 = clock()
        runCatching { translateFresh(if (from == Lang.TR) "Merhaba" else if (from == Lang.AR) "مرحبا" else "Hello", from, to) }
        "${from.code}->${to.code} ${clock() - t0} ms"
    }

    private suspend fun translateFresh(text: String, from: Lang, to: Lang): Translated {
        var lastError: Throwable? = null
        engines.forEachIndexed { i, engine ->
            val limit = if (i == engines.lastIndex) lastTimeoutMs else timeoutMs
            val t0 = clock()
            val out = try {
                withTimeoutOrNull(limit) { engine.translate(text, from, to) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                null
            }
            if (!out.isNullOrBlank()) return Translated(out, engine.name, clock() - t0, fellBack = i > 0)
        }
        throw IllegalStateException("no translation engine answered: ${lastError?.message ?: "timeout"}", lastError)
    }

    fun close() = engines.forEach { it.close() }
}
