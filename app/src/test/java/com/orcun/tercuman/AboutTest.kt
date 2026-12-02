package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AboutTest {
    @Test fun textNamesVersionPrivacyAndEveryPart() {
        val t = About.text("0.2-dev")
        assertTrue(t.startsWith("Tercüman 0.2-dev"))
        assertTrue(t.contains("hiçbir şey telefondan çıkmaz"))
        for (p in About.parts) assertTrue(p.name, t.contains(p.name))
    }

    /** The in-app list and the README licence table must name the same models. */
    @Test fun matchesTheReadmeLicenceTable() {
        val readme = listOf("README.md", "../README.md").map { File(it) }.first { it.exists() }.readText()
        val table = readme.substringAfter("| Model | Licence | Free software? |").substringBefore("\n\n")
        val names = table.lines().drop(2).filter { it.startsWith("|") }.map { it.split('|')[1].trim() }
        val inApp = About.parts.map { it.name }
        for (n in names) {
            val key = n.split(' ').first()
            assertTrue("README lists $n but the app does not", inApp.any { it.startsWith(key) })
        }
        assertEquals(6, names.size)
    }
}
