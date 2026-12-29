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

    @Test fun ownerButtonIsAlwaysTurkish() {
        assertEquals(Lang.TR, LangRouting.forcedFor(Side.OWNER, null))
        assertEquals(Lang.TR, LangRouting.forcedFor(Side.OWNER, Lang.EN))
    }
    @Test fun partnerButtonUsesTheDilOverrideUnlessItIsTurkish() {
        assertEquals(null, LangRouting.forcedFor(Side.PARTNER, null))
        assertEquals(Lang.EN, LangRouting.forcedFor(Side.PARTNER, Lang.EN))
        assertEquals(null, LangRouting.forcedFor(Side.PARTNER, Lang.TR))
        assertEquals(Lang.TR, LangRouting.forcedFor(Side.ANY, Lang.TR))
    }
    @Test fun partnerClipsNeverBecomeTurkish() {
        assertEquals(Lang.AR to false, LangRouting.routePartner("ar", "مرحبا", Lang.EN))
        assertEquals(Lang.EN to false, LangRouting.routePartner("en", "Hello", Lang.AR))
        assertEquals(Lang.AR to true, LangRouting.routePartner("fa", "شلونك", Lang.EN))
        assertEquals(Lang.AR to true, LangRouting.routePartner("tr", "selam aleykum", Lang.AR))
        assertEquals(Lang.EN to true, LangRouting.routePartner("tr", "yes please", Lang.EN))
        assertEquals(Lang.EN to true, LangRouting.routePartner("de", "Where is the toilet", Lang.AR))
    }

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
