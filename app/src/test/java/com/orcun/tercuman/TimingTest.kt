package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Test

class TimingTest {
    @Test fun spokenTurn() = assertEquals("⏱ tanıma 1,2 sn · çeviri 0,1 sn · ses başlangıcı 1,6 sn", Timing.line(1234, 80, 1580))
    @Test fun typedTurnHasNoRecognitionStep() = assertEquals("⏱ çeviri 0,3 sn · ses başlangıcı 0,3 sn", Timing.line(null, 300, 340))
}
