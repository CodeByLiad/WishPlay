package com.jinatra.wishplay

import com.jinatra.wishplay.domain.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private fun evidence(source: String, date: String?) = ReleaseEvidence(source, date, "https://example.com")

    @Test fun `a source that knows one platform keeps the others`() {
        val merged = mergeCheckedDates(mapOf("PC" to "2027-03-01", "PS5" to "2027-04-01"), emptyMap(), mapOf("PC" to "2027-05-01"), emptyMap())
        assertEquals(mapOf("PC" to "2027-05-01", "PS5" to "2027-04-01"), merged)
    }

    @Test fun `only the source that gave a date can take it away`() {
        val old = mapOf("PC" to "2027-03-01")
        val steam = mapOf("PC" to listOf(evidence("Steam", "2027-03-01")))
        assertEquals(old, mergeCheckedDates(old, steam, mapOf("PC" to null), mapOf("PC" to listOf(evidence("RAWG", null)))))
        assertEquals(mapOf("PC" to null), mergeCheckedDates(old, steam, mapOf("PC" to null), mapOf("PC" to listOf(evidence("Steam", null)))))
    }

    @Test fun `date changes are named for what happened`() {
        fun change(old: String?, new: String?) = dateChange(mapOf("PC" to old), mapOf("PC" to new))
        assertEquals(DateChange.LATER, change("2027-03-01", "2027-04-01"))
        assertEquals(DateChange.EARLIER, change("2027-04-01", "2027-03-01"))
        assertEquals(DateChange.ANNOUNCED, change(null, "2027-03-01"))
        assertEquals(DateChange.WITHDRAWN, change("2027-03-01", null))
        assertNull(change("2027-03-01", "2027-03-01"))
    }

    @Test fun `several reminders can be chosen but never none`() {
        assertEquals("1 day,1 week", toggleReminderLead("1 week", "1 day"))
        assertEquals("1 week", toggleReminderLead("1 week", "1 week"))
        assertEquals(listOf(1L, 7L), reminderLeads("1 day,1 week").map { it.second })
        assertEquals(listOf(7L), reminderLeads("").map { it.second })
    }

    @Test fun `a missed release alert is still shown for a day`() {
        val today = LocalDate.of(2027, 3, 2)
        assertTrue(stillWorthShowing(today, today))
        assertTrue(stillWorthShowing(today.minusDays(1), today))
        assertFalse(stillWorthShowing(today.minusDays(2), today))
        assertFalse(stillWorthShowing(today.plusDays(1), today))
    }

    @Test fun `price news follows the target when there is one`() {
        fun price(amount: Double, currency: String = "USD") = GamePrice("Steam", "$$amount", amount = amount, currency = currency)
        assertEquals(PriceNews.DROPPED, priceNews(price(60.0), price(45.0), null))
        assertNull(priceNews(price(45.0), price(45.0), null))
        assertNull(priceNews(price(60.0), price(45.0), priceTarget("USD", 40.0)))
        assertEquals(PriceNews.REACHED_TARGET, priceNews(price(45.0), price(39.0), priceTarget("USD", 40.0)))
        assertNull(priceNews(price(39.0), price(39.0), priceTarget("USD", 40.0)))
        assertNull(priceNews(price(60.0), price(45.0, "INR"), null))
    }

    @Test fun `a backup with an unloadable picture or a game without platforms still imports`() {
        val games = listOf(Game("a", "A", platforms = emptyMap(), coverUrl = "http://example.com/a.jpg", hueHex = "#1F7A6E", shapeKey = "c9"))
        val read = WishlistBackupCodec.decode(WishlistBackupCodec.encode(games)).games.single()
        assertNull(read.coverUrl)
    }
}
