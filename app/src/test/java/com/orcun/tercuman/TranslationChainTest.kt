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

    @Test fun aRepeatedQuestionComesFromTheCache() = runBlocking {
        val a = Fake("a")
        val chain = TranslationChain(listOf(a))
        val first = chain.translate("Bu ne kadar?", Lang.TR, Lang.AR)
        val again = chain.translate(" Bu ne kadar? ", Lang.TR, Lang.AR)
        assertEquals(1, a.calls)
        assertFalse(first.cached)
        assertTrue(again.cached)
        assertEquals(first.text, again.text)
        chain.translate("Bu ne kadar?", Lang.TR, Lang.EN) // another direction is another question
        assertEquals(2, a.calls)
    }

    @Test fun preferringAnotherEngineSkipsTheOldCache() = runBlocking {
        val a = Fake("a"); val b = Fake("b")
        val chain = TranslationChain(listOf(a, b))
        chain.translate("x", Lang.TR, Lang.AR)
        chain.prefer("b")
        assertEquals("out-b", chain.translate("x", Lang.TR, Lang.AR).text)
    }

    @Test fun selfTestAndEvalCanSkipTheCache() = runBlocking {
        val a = Fake("a")
        val chain = TranslationChain(listOf(a))
        chain.translate("x", Lang.TR, Lang.AR)
        val fresh = chain.translate("x", Lang.TR, Lang.AR, useCache = false)
        assertFalse(fresh.cached)
        assertEquals(2, a.calls)
    }

    @Test fun fallbackAnswersAreNotCached() = runBlocking {
        val slow = Fake("slow", delayMs = 500); val b = Fake("b")
        val chain = TranslationChain(listOf(slow, b), timeoutMs = 50)
        assertTrue(chain.translate("x", Lang.TR, Lang.AR).fellBack)
        chain.translate("x", Lang.TR, Lang.AR)
        assertEquals(2, slow.calls) // the first engine was asked again
    }

    @Test fun failuresAreNotCached() = runBlocking {
        val bad = Fake("bad", fail = true)
        val chain = TranslationChain(listOf(bad))
        repeat(2) { runCatching { chain.translate("x", Lang.TR, Lang.AR) } }
        assertEquals(2, bad.calls)
    }

    @Test fun cacheKeepsOnlyTheNewestEntries() = runBlocking {
        val a = Fake("a")
        val chain = TranslationChain(listOf(a), cacheSize = 2)
        for (t in listOf("1", "2", "3", "1")) chain.translate(t, Lang.TR, Lang.AR)
        assertEquals(4, a.calls) // "1" was pushed out by "3"
    }

    @Test fun warmUpTouchesEveryDirectionAndCachesNothing() = runBlocking {
        val a = Fake("a")
        val chain = TranslationChain(listOf(a))
        val report = chain.warmUp(listOf(Lang.TR to Lang.AR, Lang.AR to Lang.TR))
        assertEquals(2, report.size)
        assertEquals(2, a.calls)
        chain.translate("Merhaba", Lang.TR, Lang.AR)
        assertEquals(3, a.calls)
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
