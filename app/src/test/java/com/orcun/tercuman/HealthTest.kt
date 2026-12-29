package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthTest {

    @Test fun enoughMemoryGivesNoWarning() = assertEquals(null, Health.memoryWarning(2_800, lowMemory = false))

    @Test fun littleMemoryOrTheSystemFlagWarns() {
        assertEquals(
            "⚠️ Telefonun belleği az (118 MB boş). Arkadaki uygulamaları kapatın, yoksa çeviri yavaşlar.",
            Health.memoryWarning(118, lowMemory = false),
        )
        assertTrue(Health.memoryWarning(2_000, lowMemory = true) != null)
    }

    @Test fun recognitionSpeedsMeasuredOnThePhone() {
        // Calm phone (2026-12-02): 3247 ms clip heard in 1741 ms, 4138 ms in 2186 ms.
        assertFalse(Health.slow(3_247, 1_741))
        assertFalse(Health.slow(4_138, 2_186))
        // Same clips with the screen off (background cpuset): 14 to 17 s.
        assertTrue(Health.slow(3_247, 13_841))
        assertTrue(Health.slow(4_138, 17_154))
    }

    @Test fun aLongClipMayTakeLongerWithoutBeingSlow() = assertFalse(Health.slow(20_000, 9_000))

    @Test fun shortWaitsNeverCount() = assertFalse(Health.slow(1_000, 3_500))
}
