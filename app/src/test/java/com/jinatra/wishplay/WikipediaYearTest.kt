package com.jinatra.wishplay

import com.jinatra.wishplay.data.remote.api.WikidataCatalog
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WikipediaYearTest {
    private val catalog = WikidataCatalog(OkHttpClient())

    @Test fun readsOnlyABareUpcomingYearFromTheInfobox() {
        assertEquals("2027", catalog.infoboxYear("{{Infobox\n| release   = 2027\n| genre = x\n}}", 2026))
        assertEquals("2027", catalog.infoboxYear("| released = 2027<ref name=a/>\r\n", 2026))
        assertNull(catalog.infoboxYear("| release = 2019\n", 2026))
        assertNull(catalog.infoboxYear("| release = {{Video game release|WW|2027}}\n", 2026))
    }
}
