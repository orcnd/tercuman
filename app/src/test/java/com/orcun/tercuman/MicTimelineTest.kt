package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MicTimelineTest {
    private val sr = 16_000
    private val win = 512 // 32 ms

    private fun MicTimeline.feed(windows: Int, speech: Boolean) = repeat(windows) { fed(win, speech) }

    @Test fun speechRightAfterUnmuteIsFlaggedAsClipped() {
        val t = MicTimeline(sr)
        repeat(100) { t.dropped(win) } // 3.2 s muted while the phone spoke
        t.reopened()
        t.feed(1, speech = false)
        t.feed(20, speech = true)
        val r = t.utterance()
        assertEquals(3200L, r.droppedMs)
        assertEquals(32L, r.onsetAfterOpenMs)
        assertTrue(r.likelyClipped)
    }

    @Test fun speechWellAfterUnmuteIsNotClipped() {
        val t = MicTimeline(sr)
        repeat(50) { t.dropped(win) }
        t.reopened()
        t.feed(30, speech = false) // ~1 s of silence first
        t.feed(20, speech = true)
        val r = t.utterance()
        assertFalse(r.likelyClipped)
        assertEquals(960L, r.onsetAfterOpenMs)
    }

    @Test fun secondUtteranceAfterOpenIsNeverClipped() {
        val t = MicTimeline(sr)
        t.reopened()
        t.feed(20, speech = true)
        assertTrue(t.utterance().likelyClipped)
        t.feed(10, speech = false)
        t.feed(20, speech = true)
        val second = t.utterance()
        assertFalse(second.likelyClipped)
        assertEquals(null, second.onsetAfterOpenMs)
        assertEquals(0L, second.droppedMs)
    }
}
