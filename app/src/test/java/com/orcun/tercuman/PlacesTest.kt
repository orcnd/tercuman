package com.orcun.tercuman

import com.orcun.tercuman.Places.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacesTest {
    private val hotel = Place("Rove Downtown Hotel", "312 Al Sa'ada Street, Downtown Dubai")

    @Test fun roundTripSurvivesTabsAndNewlinesInInput() {
        val messy = Place("Otel\tadı", "Cadde 1\nDubai")
        val back = Places.decode(Places.encode(listOf(hotel, messy)))
        assertEquals(listOf(hotel, Place("Otel adı", "Cadde 1 Dubai")), back)
        assertEquals(emptyList<Place>(), Places.decode(null))
        assertEquals(emptyList<Place>(), Places.decode("broken line"))
    }

    @Test fun cardAsksTheDriverInArabicAndEnglish() {
        val c = Places.card(hotel)
        assertTrue(c.startsWith("من فضلك خذني إلى:\nPlease take me to:"))
        assertTrue(c.endsWith("Rove Downtown Hotel\n312 Al Sa'ada Street, Downtown Dubai"))
        assertTrue(Places.card(Place("Dubai Mall", "")).endsWith("Dubai Mall"))
    }

    @Test fun upsertReplacesBySameNameAndPutsItFirst() {
        val other = Place("Dubai Mall", "")
        val list = Places.upsert(listOf(other, hotel), Place("rove downtown hotel", "new address"))
        assertEquals(listOf(Place("rove downtown hotel", "new address"), other), list)
        val again = Places.upsert(list, Place("rove downtown\nhotel ", "x"))
        assertEquals(2, again.size)
    }
}
