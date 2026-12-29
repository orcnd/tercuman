package com.orcun.tercuman

import com.orcun.tercuman.Numbers.Currency.AED
import com.orcun.tercuman.Numbers.Price
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickRepliesTest {
    @Test fun everyReplyHasAllThreeLanguages() {
        for (r in QuickReplies.all) {
            assertTrue(r.ar, LangRouting.hasArabicScript(r.ar))
            assertTrue(r.en.isNotBlank() && !LangRouting.hasArabicScript(r.en))
            assertTrue(r.tr.isNotBlank())
        }
        assertEquals("Yes", QuickReplies.all[0].label(Lang.EN))
        assertEquals("نعم", QuickReplies.all[0].label(Lang.AR))
    }

    @Test fun typedPriceReadsTheSameAsASpokenOne() {
        assertEquals("Fiyat: 1.250 dirhem.", QuickReplies.priceForOwner(1250.0))
        // The owner's text goes through the same price finder, so the 💰 line with lira shows up too.
        assertEquals(listOf(Price(1250.0, AED)), Numbers.prices(QuickReplies.priceForOwner(1250.0)))
        assertEquals("Price: 12,5 AED", QuickReplies.priceForPartner(12.5, Lang.EN))
        assertEquals(listOf(Price(45.0, AED)), Numbers.prices(QuickReplies.priceForPartner(45.0, Lang.AR)))
    }
}
