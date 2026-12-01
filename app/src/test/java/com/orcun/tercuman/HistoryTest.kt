package com.orcun.tercuman

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Locale
import java.util.TimeZone

class HistoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val e = History.Entry(1_700_000_000_000, Lang.AR, Conversation.Kind.TRANSLATED, "كم السعر؟\tsatır\nikinci \\ ters\r son")

    @Test fun encodeDecodeRoundTripKeepsTabsNewlinesAndBackslashes() =
        assertEquals(e, History.decode(History.encode(e)))

    @Test fun brokenLinesAreSkipped() {
        assertNull(History.decode("garbage"))
        assertNull(History.decode("1\txx\tHEARD\ttext"))
        assertNull(History.decode("1\ttr\tNOPE\ttext"))
    }

    @Test fun keepsOnlyTheNewestEntriesAndSurvivesARestart() {
        val f = tmp.newFile("history.tsv")
        val h = History(f, keep = 5)
        repeat(30) { h.add(History.Entry(it.toLong(), Lang.TR, Conversation.Kind.HEARD, "cümle $it")) }
        val again = History(f, keep = 5).load()
        assertEquals(5, again.size)
        assertEquals("cümle 29", again.last().text)
        h.clear()
        assertEquals(0, History(f, keep = 5).load().size)
    }

    @Test fun rendersReadableText() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val text = History.render(listOf(
            History.Entry(0, Lang.TR, Conversation.Kind.HEARD, "Ne kadar?"),
            History.Entry(60_000, Lang.AR, Conversation.Kind.TRANSLATED, "كم؟"),
            History.Entry(60_000, Lang.TR, Conversation.Kind.PRICE, "💰 40 AED"),
        ), Locale.ROOT)
        assertEquals("01.01 00:00 TR 🎤 Ne kadar?\n01.01 00:01 AR ↪ كم؟\n01.01 00:01 TR 💰 40 AED", text)
    }

    @Test fun volumeWarnings() {
        assertEquals("🔇 Medya sesi kapalı, çeviri duyulmaz. Ses tuşuyla açın.", VolumeCheck.warning(0, 15))
        assertEquals("🔈 Medya sesi çok kısık, ses tuşuyla artırın.", VolumeCheck.warning(2, 15))
        assertNull(VolumeCheck.warning(3, 15))
        assertNull(VolumeCheck.warning(10, 15))
    }
}
