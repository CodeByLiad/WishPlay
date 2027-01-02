package com.jinatra.wishplay

import com.jinatra.wishplay.ui.store.sourceDownNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FreeSourceNoteTest {
    private val down = "GamerPower, the free games source, is down right now."

    @Test
    fun saysWhenTheSourceIsDownAndWhenThePhoneIsOffline() {
        assertEquals("$down Showing the last saved list.", sourceDownNote(online = true, saved = true, epic = true))
        assertEquals("$down Only Epic Games for now.", sourceDownNote(online = true, saved = false, epic = true))
        assertEquals("$down Try again later.", sourceDownNote(online = true, saved = false, epic = false))
        assertEquals("You seem to be offline. Showing the last saved list.", sourceDownNote(online = false, saved = true, epic = true))
        assertNull(sourceDownNote(online = false, saved = false, epic = false))
    }
}
