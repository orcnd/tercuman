package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfTestTest {

    @Test fun resampleChangesLengthByTheRateRatio() {
        val x = FloatArray(44_100) { (it % 100) / 100f }
        assertEquals(16_000, SelfTest.resample(x, 44_100, 16_000).size)
        assertEquals(x.size, SelfTest.resample(x, 16_000, 16_000).size)
    }

    @Test fun resampleInterpolatesBetweenSamples() {
        val out = SelfTest.resample(floatArrayOf(0f, 1f), from = 1, to = 2)
        assertEquals(4, out.size)
        assertEquals(0.5f, out[1], 1e-6f)
    }

    @Test fun similarityIgnoresCaseAndPunctuation() {
        assertEquals(1.0, SelfTest.similarity("Bu elbisenin fiyatı ne kadar?", "bu elbisenin fiyatı ne kadar"), 1e-9)
        assertTrue(SelfTest.similarity("كم سعر هذا القميص؟", "كم سعر هذا القميس") > 0.9)
        assertEquals(0.0, SelfTest.similarity("Where is the metro station?", ""), 1e-9)
    }

    @Test fun aResultIsOkOnlyWhenLanguageTextAndTranslationAreRight() {
        val c = SelfTest.cases[0]
        val good = SelfTest.Result(c, "Bu elbisenin fiyatı ne kadar?", Lang.TR, "كم سعر هذا الفستان؟", 900, 1200, 80)
        assertTrue(good.ok)
        assertFalse(good.copy(heardLang = Lang.EN).ok)
        assertFalse(good.copy(heard = "merhaba").ok)
        assertFalse(good.copy(translated = "").ok)
        assertFalse(good.copy(error = "ses modeli yok").ok)
    }

    @Test fun reportSaysWhetherTheTestWasReallyOffline() {
        val c = SelfTest.cases[2]
        val r = SelfTest.Result(c, "Where is the metro station?", Lang.EN, "Metro istasyonu nerede?", 700, 900, 60)
        val text = SelfTest.report(listOf(r), offline = true)
        assertTrue(text.startsWith("📴"))
        assertTrue(text.contains("✅ İngilizce: ses 0,7 sn · tanıma 0,9 sn (%100, en) · çeviri 0,1 sn"))
        assertTrue(text.endsWith("Hepsi çalışıyor."))
        assertTrue(SelfTest.report(listOf(r), offline = false).startsWith("⚠️"))
    }

    @Test fun reportCarriesTheMemoryWarning() {
        val r = SelfTest.Result(SelfTest.cases[2], "Where is the metro station?", Lang.EN, "Metro istasyonu nerede?", 700, 900, 60)
        val warning = Health.memoryWarning(118, lowMemory = false)
        assertEquals(warning, SelfTest.report(listOf(r), offline = true, memory = warning).lines()[1])
    }
}
