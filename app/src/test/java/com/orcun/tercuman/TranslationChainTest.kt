package com.orcun.tercuman

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationChainTest {

    private class Fake(
        override val name: String,
        private val delayMs: Long = 0,
        private val fail: Boolean = false,
        private val output: String = "out-$name",
    ) : TranslationEngine {
        var calls = 0
        override suspend fun isReady() = true
        override suspend fun download() {}
        override suspend fun translate(text: String, from: Lang, to: Lang): String {
            calls++
            if (delayMs > 0) delay(delayMs)
            if (fail) error("$name failed")
            return output
        }
    }

    @Test fun firstEngineWins() = runBlocking {
        val a = Fake("a"); val b = Fake("b")
        val r = TranslationChain(listOf(a, b)).translate("x", Lang.TR, Lang.EN)
        assertEquals("out-a", r.text); assertEquals("a", r.engine); assertFalse(r.fellBack)
        assertEquals(0, b.calls)
    }

    @Test fun errorFallsBackToNextEngine() = runBlocking {
        val r = TranslationChain(listOf(Fake("a", fail = true), Fake("b"))).translate("x", Lang.TR, Lang.EN)
        assertEquals("b", r.engine); assertTrue(r.fellBack)
    }

    @Test fun blankOutputFallsBack() = runBlocking {
        val r = TranslationChain(listOf(Fake("a", output = "  "), Fake("b"))).translate("x", Lang.TR, Lang.EN)
        assertEquals("b", r.engine)
    }

    @Test fun slowEngineTimesOutAndFallsBack() = runBlocking {
        val r = TranslationChain(listOf(Fake("slow", delayMs = 500), Fake("b")), timeoutMs = 50)
            .translate("x", Lang.TR, Lang.EN)
        assertEquals("b", r.engine)
    }

    @Test fun lastEngineGetsTheLongerLimit() = runBlocking {
        // A single slow engine must still answer: there is nothing to fall back to.
        val r = TranslationChain(listOf(Fake("only", delayMs = 120)), timeoutMs = 50, lastTimeoutMs = 2_000)
            .translate("x", Lang.TR, Lang.EN)
        assertEquals("only", r.engine)
    }

    @Test(expected = IllegalStateException::class)
    fun allEnginesFailingThrows() {
        runBlocking { TranslationChain(listOf(Fake("a", fail = true), Fake("b", fail = true))).translate("x", Lang.TR, Lang.EN) }
    }

    @Test fun preferMovesNamedEngineFirst() = runBlocking {
        val chain = TranslationChain(listOf(Fake("mlkit"), Fake("gemma")))
        assertTrue(chain.prefer("gemma"))
        assertEquals(listOf("gemma", "mlkit"), chain.names)
        assertEquals("gemma", chain.translate("x", Lang.TR, Lang.AR).engine)
    }

    @Test fun preferUnknownEngineKeepsOrder() {
        val chain = TranslationChain(listOf(Fake("mlkit"), Fake("gemma")))
        assertFalse(chain.prefer("bergamot"))
        assertEquals(listOf("mlkit", "gemma"), chain.names)
    }
}
