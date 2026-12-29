package com.jinatra.wishplay

import com.jinatra.wishplay.data.remote.api.WikipediaCatalog
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WikipediaCatalogTest {
    private val catalog = WikipediaCatalog(OkHttpClient())
    private val today = LocalDate.of(2026, 10, 1)
    private val box = """{{Infobox video game
| released  = {{Video game release|WW|January 15, 2027}}<ref>published 3 May 2026</ref>
| platforms = {{ubl|[[Android (operating system)|Android]]|[[iOS]]|[[Nintendo Switch 2]]|[[Windows]]}}
}}"""

    @Test fun readsTheReleaseDayAndPlatforms() {
        assertEquals("2027-01-15" to null, catalog.releaseOf(catalog.field(box, "released?"), today))
        assertEquals(listOf("PC", "Switch 2", "Android", "iOS"), catalog.platformsOf(catalog.field(box, "platforms?")))
    }

    @Test fun keepsOnlyTheYearWhenThereIsNoDay() {
        assertEquals(null to "2027", catalog.releaseOf(" 2027\n", today))
        assertEquals("2026-11-19" to null, catalog.releaseOf("19 November 2026", today))
        assertEquals(null to null, catalog.releaseOf("TBA", today))
    }
}

class PlaceholderDateTest {
    @Test fun aPlaceholderYearIsNotADate() {
        assertEquals(null, com.jinatra.wishplay.domain.model.validReleaseDate("1900-01-01"))
        assertEquals("1998-11-19", com.jinatra.wishplay.domain.model.validReleaseDate("1998-11-19"))
    }
}
