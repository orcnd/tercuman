package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LangRoutingTest {
    @Test fun turkishDetected() = assertEquals(Lang.TR to false, LangRouting.route("tr", "Merhaba, nasılsınız?"))
    @Test fun arabicDetectedWithTags() = assertEquals(Lang.AR to false, LangRouting.route("<|ar|>", "مرحبا"))
    @Test fun englishDetected() = assertEquals(Lang.EN to false, LangRouting.route("en", "Where is the metro?"))
    @Test fun persianGuessFallsBackToArabicAndRedecodes() =
        assertEquals(Lang.AR to true, LangRouting.route("fa", "شلونك"))
    @Test fun azerbaijaniGuessWithTurkishLettersGoesToTurkish() =
        assertEquals(Lang.TR to true, LangRouting.route("az", "Necəsən, iyi misin? Çok güzel"))
    @Test fun latinGuessGoesToEnglishWhenPartnerSpeaksEnglish() =
        assertEquals(Lang.EN to true, LangRouting.route("nl", "Where is the station", Lang.EN))
    @Test fun latinGuessGoesToTurkishWhenPartnerSpeaksArabic() =
        assertEquals(Lang.TR to true, LangRouting.route("", "Su lutfen", Lang.AR))
    @Test fun turkishLettersBeatEnglishPartner() =
        assertEquals(Lang.TR to true, LangRouting.route("az", "Teşekkürler", Lang.EN))

    @Test fun junk() {
        assertTrue(LangRouting.isJunk(""))
        assertTrue(LangRouting.isJunk("..."))
        assertTrue(LangRouting.isJunk("Altyazı M.K."))
        assertTrue(LangRouting.isJunk("اشتركوا في القناة"))
        assertTrue(LangRouting.isJunk("Thanks for watching!"))
        assertFalse(LangRouting.isJunk("Teşekkürler"))
        assertFalse(LangRouting.isJunk("كم السعر؟"))
    }
}
