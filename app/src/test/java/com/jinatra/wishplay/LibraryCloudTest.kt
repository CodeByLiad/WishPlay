package com.jinatra.wishplay

import com.jinatra.wishplay.data.local.entity.LibraryEntryEntity
import com.jinatra.wishplay.data.repository.libraryFromCloud
import com.jinatra.wishplay.data.repository.toCloudJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryCloudTest {
    @Test fun playDetailsSurviveTheRoundTrip() {
        val entry = LibraryEntryEntity("g", "PLAYED", 2, 40, 5, "note", "[\"Steam\"]", 123L)
        assertEquals(entry, libraryFromCloud("g", entry.toCloudJson()))
    }

    @Test fun unreadableCloudValuesAreIgnored() {
        assertNull(libraryFromCloud("g", "{\"status\":\"NOPE\",\"updatedAt\":1}"))
        assertNull(libraryFromCloud("g", "not json"))
    }
}
