package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Fixtures are real Whisper small int8 outputs for macOS voices reading the sentence on the left (2026-12-02). */
class GlossaryTest {

    private fun tr(s: String) = Glossary.fix(s, Lang.TR)
    private fun en(s: String) = Glossary.fix(s, Lang.EN)

    @Test fun turkishPlaceNamesWithSuffixes() {
        assertEquals("Pardon, Burj Khalifa ne tarafta.", tr("Pardon, Burj Kalifane tarafta."))
        assertEquals("Abu Dhabi'ye nasıl gidebilirim?", tr("Abud Habib'e nasıl gidebilirim?"))
        assertEquals("Dubai Mall ile gitmek istiyorum.", tr("Dubai mal ile gitmek istiyorum."))
        assertEquals("Palm Jumeirah'ta Atlantis'i oteline gidiyoruz.", tr("Palmjö Meirahta Atlantis'i oteline gidiyoruz."))
        assertEquals("Nol kartı nereden alabilirim?", tr("Noel kartı nereden alabilirim?"))
        assertEquals("Burj Al Arab'ın önünde fotoğraf çekelim.", tr("Burjalarıdın önünde fotoğraf çekelim."))
        assertEquals("Abu Dhabi'ye nasıl giderim?", tr("Abdabi'ye nasıl giderim?"))
    }

    @Test fun englishPlaceNames() {
        assertEquals("You can top up your Nol card at the metro station.", en("You can top up your Nal card at the metro station."))
        assertEquals("The Dubai Frame is near Zabeel Park.", en("The Dubai frame is near Zabiel Park."))
        assertEquals("We are staying at a hotel in Al Barsha.", en("We are staying at a hotel in Al-Barsha."))
    }

    @Test fun correctTextIsLeftAlone() {
        for (s in listOf("Deira'daki otelimize dönelim.", "Dubai Marina'ya metro ile gidebilir miyiz?",
            "Bizi Jumeirah Plajına götürür müsünüz?", "Bu elbisenin fiyatı ne kadar?", "Merhaba, en yakın metro istasyonu nerede?",
            "Kara mal değil, ne kadar?", "Bu dere çok güzel.", "Noel'de ne yapıyorsunuz?",
            "Şarj aleti var mı?", "Telefonu şarja takabilir miyim?", "Şarjı bitti.", "Sara nerede?", "Dera geldi mi?",
            "Dubai Frame'e gidelim.", "Global Village'ın girişi nerede?", "Dubai, mall nerede?")) assertEquals(s, tr(s))
        for (s in listOf("I have no card.", "No card, only cash.", "Debra is here.")) assertEquals(s, en(s))
        assertEquals("How can I go to Abu Dhabi?", en("How can I go to Abu Dhabi?"))
        assertEquals("Take us to the Dubai Mall, please.", en("Take us to the Dubai Mall, please."))
    }

    @Test fun arabicIsNotTouched() = assertEquals("كم سعر هذا؟", Glossary.fix("كم سعر هذا؟", Lang.AR))
}

class GlossaryFalsePositiveTest {
    private fun file(rel: String): File = listOf(rel, "../$rel").map { File(it) }.first { it.exists() }

    /** Every Turkish and English sentence of the eval set and the phrasebook must come out unchanged. */
    @Test fun everydaySentencesAreNotChanged() {
        val texts = ArrayList<Pair<Lang, String>>()
        file("src/main/assets/phrasebook.tsv").let { f ->
            Phrasebook.parse(f.readText()).forEach { texts += Lang.TR to it.tr; texts += Lang.EN to it.en }
        }
        file("tools/eval/sentences.tsv").readLines().drop(1).map { it.split('\t') }.filter { it.size >= 5 }.forEach { c ->
            for (s in listOf(c[3], c[4])) {
                if (LangRouting.hasArabicScript(s)) continue
                texts += (if (LangRouting.hasTurkishLetters(s) || c[2].startsWith("tr") && s == c[3] || c[2].endsWith("tr") && s == c[4]) Lang.TR else Lang.EN) to s
            }
        }
        val changed = texts.mapNotNull { (l, s) -> Glossary.fix(s, l).takeIf { it != s }?.let { "$s -> $it" } }
        org.junit.Assert.assertEquals("changed: $changed", emptyList<String>(), changed)
        org.junit.Assert.assertTrue(texts.size > 100)
    }
}
