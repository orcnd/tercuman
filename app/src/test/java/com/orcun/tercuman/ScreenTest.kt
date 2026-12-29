package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTest {
    @Test fun staysAwakeForThreeMinutesAfterActivity() {
        assertTrue(Screen.stayAwake(0, 60_000))
        assertTrue(Screen.stayAwake(0, Screen.AWAKE_MS - 1))
        assertFalse(Screen.stayAwake(0, Screen.AWAKE_MS))
    }

    @Test fun highContrastIsBlackOnWhite() {
        val p = Screen.palette(true)
        assertEquals(0xFFFFFFFF.toInt(), p.trBg)
        assertEquals(0xFF000000.toInt(), p.ink)
        // The normal palette matches res/values/colors.xml (tr_bg, ar_bg, ink).
        assertEquals(Screen.Palette(0xFFFFF7F0.toInt(), 0xFFEEF6F3.toInt(), 0xFF1B1B1B.toInt()), Screen.palette(false))
    }
}
