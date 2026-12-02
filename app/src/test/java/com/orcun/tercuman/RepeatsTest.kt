package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatsTest {
    @Test fun repeatedSentencesKeepOne() {
        assertEquals("Teşekkürler.", Repeats.clean("Teşekkürler. Teşekkürler. Teşekkürler."))
        assertEquals("Merhaba. Ne kadar?", Repeats.clean("Merhaba. Ne kadar? Ne kadar? Ne kadar?"))
        assertEquals("شكرا لكم.", Repeats.clean("شكرا لكم. شكرا لكم. شكرا لكم. شكرا لكم."))
    }

    @Test fun repeatedPhrasesInsideASentenceKeepOne() {
        assertEquals("I will go to the", Repeats.clean("I will go to the go to the go to the go to the"))
        assertEquals("evet evet", Repeats.clean("evet evet")) // twice is normal speech
        assertEquals("çok", Repeats.clean("çok çok çok çok çok çok"))
        assertEquals("bir şey", Repeats.clean("bir şey bir şey bir şey bir şey"))
        assertEquals("Go to the hotel.", Repeats.clean("Go to the hotel, go to the hotel, go to the hotel, go to the hotel."))
    }

    @Test fun normalSentencesAreUntouched() {
        for (s in listOf("Bu elbisenin fiyatı ne kadar?", "Okay, the taxi costs 40 dirhams.", "كم سعر هذا القميص؟",
            "Hayır hayır, öyle değil.", "Dur. Dur!", "No, no, no!", "çok çok çok güzel", "Hayır, hayır, hayır, olmaz.",
            "beş sıfır sıfır sıfır dirhem", "five zero zero zero zero", "Oda 5 5 5 5 5.", "صفر صفر صفر صفر صفر")) assertEquals(s, Repeats.clean(s))
    }

    @Test fun evalAndPhrasebookSentencesAreUntouched() {
        fun file(rel: String) = listOf(rel, "../$rel").map { java.io.File(it) }.first { it.exists() }
        val texts = Phrasebook.parse(file("src/main/assets/phrasebook.tsv").readText()).flatMap { listOf(it.tr, it.ar, it.en) } +
            file("tools/eval/sentences.tsv").readLines().filter { !it.startsWith("#") }.map { it.split('\t') }.filter { it.size >= 5 }.flatMap { listOf(it[3], it[4]) }
        val changed = texts.filter { Repeats.clean(it) != it.trim() }
        assertEquals(emptyList<String>(), changed)
    }
}
