package com.jinatra.wishplay

import com.jinatra.wishplay.ui.road.dominantHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PosterColourTest {
    @Test fun aMostlyRedPosterGivesARedBackground() {
        val pixels = IntArray(100) { if (it < 70) 0xFFD02010.toInt() else 0xFF2060D0.toInt() }
        val hex = dominantHex(pixels)
        val (r, g, b) = listOf(1, 3, 5).map { hex.substring(it, it + 2).toInt(16) }
        assertTrue(hex, r > g * 2 && r > b * 2)
    }

    @Test fun greyArtGivesDarkGrey() {
        assertEquals("#34343C", dominantHex(IntArray(100) { 0xFF808080.toInt() }))
    }
}
