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

data class Translated(val text: String, val engine: String, val millis: Long, val fellBack: Boolean)

/**
 * Tries engines in order and returns the first non-blank answer. Every engine but the last gets [timeoutMs], so a
 * slow or stuck engine falls back to the next one; the last engine gets [lastTimeoutMs] because nothing comes after it.
 */
class TranslationChain(
    engines: List<TranslationEngine>,
    private val timeoutMs: Long = 3_000,
    private val lastTimeoutMs: Long = 15_000,
    private val clock: () -> Long = System::currentTimeMillis,
) {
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

    suspend fun translate(text: String, from: Lang, to: Lang): Translated {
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
