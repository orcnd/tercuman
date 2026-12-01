package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideTest {
    @Test fun guideMentionsEveryControl() {
        for (mark in listOf("Hazırla", "🎤", "⛶", "🔊", "📖", "⇅", "⋯")) assertTrue(mark, Guide.text.contains(mark))
    }

    @Test fun sizeIndexPicksTheClosestChoice() {
        assertEquals(1, Guide.sizeIndex(1.0f))
        assertEquals(3, Guide.sizeIndex(1.6f))
        assertEquals(0, Guide.sizeIndex(0.5f))
        assertEquals(2, Guide.sizeIndex(1.2f))
    }
}
