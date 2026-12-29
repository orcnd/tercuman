package com.orcun.tercuman

import com.orcun.tercuman.Numbers.Currency.AED
import com.orcun.tercuman.Numbers.Currency.TRY
import com.orcun.tercuman.Numbers.Currency.USD
import com.orcun.tercuman.Numbers.Price
import org.junit.Assert.assertEquals
import org.junit.Test

class NumbersTest {

    @Test fun arabicIndicDigitsBecomeWesternDigits() =
        assertEquals("120 درهم و 3.5", Numbers.westernDigits("١٢٠ درهم و ٣٫٥"))

    @Test fun digitsWithCurrency() {
        assertEquals(listOf(Price(40.0, AED)), Numbers.prices("Okay, the taxi costs 40 dirhams."))
        assertEquals(listOf(Price(40.0, AED)), Numbers.prices("Taksi 40 dirhem tutar."))
        assertEquals(listOf(Price(120.0, AED)), Numbers.prices("آخر سعر ١٢٠ درهم"))
        assertEquals(listOf(Price(55.0, AED)), Numbers.prices("That is AED 55 please"))
        assertEquals(listOf(Price(12.5, USD)), Numbers.prices("It is $12.50"))
    }

    @Test fun thousandsSeparatorsAndDecimals() {
        assertEquals(listOf(Price(1250.0, AED)), Numbers.prices("1.250 dirhem"))
        assertEquals(listOf(Price(1250.0, AED)), Numbers.prices("1,250 dirhams"))
        assertEquals(listOf(Price(12.5, AED)), Numbers.prices("12,50 dirhem"))
    }

    @Test fun turkishNumberWords() {
        assertEquals(listOf(Price(40.0, AED)), Numbers.prices("Yaklaşık kırk dirhem tutar."))
        assertEquals(listOf(Price(120.0, AED)), Numbers.prices("Son fiyat yüz yirmi dirhem."))
        assertEquals(listOf(Price(2500.0, TRY)), Numbers.prices("iki bin beş yüz lira"))
        assertEquals(listOf(Price(100.0, AED)), Numbers.prices("Bu çok pahalı, yüz dirhem olur mu?"))
    }

    @Test fun englishNumberWords() {
        assertEquals(listOf(Price(40.0, AED)), Numbers.prices("It will be about forty dirhams."))
        assertEquals(listOf(Price(125.0, AED)), Numbers.prices("one hundred and twenty five dirhams"))
        assertEquals(listOf(Price(100.0, AED)), Numbers.prices("a hundred dirhams"))
    }

    @Test fun arabicNumberWords() {
        assertEquals(listOf(Price(120.0, AED)), Numbers.prices("آخر سعر مئة وعشرين درهم"))
        assertEquals(listOf(Price(100.0, AED)), Numbers.prices("هل يمكن بمئة درهم؟"))
        assertEquals(listOf(Price(25.0, AED)), Numbers.prices("خمسة وعشرين درهم"))
        assertEquals(listOf(Price(40.0, AED)), Numbers.prices("أربعين درهم"))
    }

    @Test fun digitsFollowedByAScaleWord() {
        assertEquals(listOf(Price(5000.0, AED)), Numbers.prices("5 bin dirhem"))
        assertEquals(listOf(Price(300.0, AED)), Numbers.prices("3 yüz dirhem"))
        assertEquals(listOf(Price(2000.0, AED)), Numbers.prices("2 thousand dirhams"))
    }

    @Test fun capitalDottedIStartsATurkishNumber() =
        assertEquals(listOf(Price(250.0, AED)), Numbers.prices("İki yüz elli dirhem"))

    @Test fun wordsInCapitalsInBothLanguages() {
        assertEquals(listOf(Price(56.0, AED)), Numbers.prices("FIFTY SIX DIRHAMS"))
        assertEquals(listOf(Price(46.0, AED)), Numbers.prices("KIRK ALTI DİRHEM"))
    }

    @Test fun spokenRangesKeepTheLastValueInsteadOfAddingUp() {
        assertEquals(listOf(Price(10.0, TRY)), Numbers.prices("beş on lira"))
        assertEquals(listOf(Price(300.0, AED)), Numbers.prices("iki üç yüz dirhem"))
        assertEquals(listOf(Price(30.0, AED)), Numbers.prices("twenty thirty dirhams"))
        // Real compounds still add up.
        assertEquals(listOf(Price(25.0, AED)), Numbers.prices("twenty five dirhams"))
        assertEquals(listOf(Price(35.0, AED)), Numbers.prices("otuz beş dirhem"))
        assertEquals(listOf(Price(15.0, AED)), Numbers.prices("on beş dirhem"))
        assertEquals(listOf(Price(25.0, AED)), Numbers.prices("خمسة وعشرين درهم"))
    }

    @Test fun aCurrencyBeforeANumberWordIsNotAPrice() =
        assertEquals(emptyList<Price>(), Numbers.prices("You can pay in AED on arrival"))

    @Test fun numbersWithoutCurrencyAreNotPrices() {
        assertEquals(emptyList<Price>(), Numbers.prices("Saat 8.30'da dört kişilik masa"))
        assertEquals(emptyList<Price>(), Numbers.prices("Room 405 please"))
    }

    @Test fun typedAmounts() {
        assertEquals(1500.0, Numbers.amount("1,500")!!, 1e-9)
        assertEquals(1250.0, Numbers.amount("1.250")!!, 1e-9)
        assertEquals(12.5, Numbers.amount("12,50")!!, 1e-9)
        assertEquals(45.0, Numbers.amount("٤٥")!!, 1e-9)
        assertEquals(null, Numbers.amount("abc"))
        assertEquals(5.0, Numbers.amount("5.")!!, 1e-9)
        assertEquals(0.5, Numbers.amount(".5")!!, 1e-9)
        assertEquals(0.5, Numbers.amount(".500")!!, 1e-9)
        assertEquals(0.25, Numbers.amount(",250")!!, 1e-9)
    }

    @Test fun oldRateGetsAReminder() {
        val day = 86_400_000L
        assertEquals(null, Numbers.rateNote(0, 10 * day))
        assertEquals(null, Numbers.rateNote(day, 3 * day))
        assertEquals("Kur 4 gün önce girildi, güncel olmayabilir (⋯ → Dirhem kuru).", Numbers.rateNote(day, 5 * day))
    }

    @Test fun samePriceMentionedTwiceIsListedOnce() =
        assertEquals(listOf(Price(40.0, AED)), Numbers.prices("40 dirhem, evet 40 dirhem"))

    @Test fun priceLineShowsLiraWhenARateIsSet() {
        assertEquals("💰 40 AED ≈ 480 TL", Numbers.priceLine(listOf(Price(40.0, AED)), aedToTry = 12.0))
        assertEquals("💰 40 AED", Numbers.priceLine(listOf(Price(40.0, AED)), aedToTry = null))
        assertEquals("💰 1.250 AED ≈ 15.000 TL", Numbers.priceLine(listOf(Price(1250.0, AED)), aedToTry = 12.0))
        assertEquals("💰 12,5 AED ≈ 150 TL · 300 TL", Numbers.priceLine(listOf(Price(12.5, AED), Price(300.0, TRY)), 12.0))
        assertEquals(null, Numbers.priceLine(emptyList(), 12.0))
    }
}
