package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PhrasebookTest {

    @Test fun parsesRowsAndSkipsCommentsAndBrokenLines() {
        val tsv = "# header\n🚕 Taksi\tDur\tقف\tStop\r\nbroken\tline\n\n🍽 Yemek\tSu\tماء\tWater\n"
        val p = Phrasebook.parse(tsv)
        assertEquals(2, p.size)
        assertEquals("قف", p[0].text(Lang.AR))
        assertEquals("Water", p[1].text(Lang.EN))
        assertEquals(listOf("🚕 Taksi", "🍽 Yemek"), Phrasebook.categories(p))
    }

    @Test fun shippedPhrasebookIsComplete() {
        val f = listOf("src/main/assets/phrasebook.tsv", "app/src/main/assets/phrasebook.tsv").map(::File).first { it.exists() }
        val p = Phrasebook.parse(f.readText())
        assertTrue("expected about 40 phrases, got ${p.size}", p.size >= 40)
        assertTrue(p.all { LangRouting.hasArabicScript(it.ar) && !LangRouting.hasArabicScript(it.en) })
        assertEquals(p.size, p.map { it.tr }.distinct().size)
    }
}
