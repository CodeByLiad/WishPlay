package com.jinatra.wishplay

import com.jinatra.wishplay.data.remote.api.StoreOffer
import com.jinatra.wishplay.data.remote.api.bestPrice
import org.junit.Assert.assertEquals
import org.junit.Test

class BestPriceTest {
    private fun steam(amount: Double, currency: String) =
        StoreOffer("Steam", "$amount", amount, 0, "", local = true, usd = 38.99, currency = currency)
    private val shop = StoreOffer("Shop", "$33.90", 33.90, 0, "", local = false, usd = 33.90)

    @Test fun dollarsWatchTheCheapestShop() = assertEquals("Shop", bestPrice(listOf(steam(38.99, "USD"), shop))?.store)
    @Test fun otherCurrenciesStayOnSteam() = assertEquals("Steam", bestPrice(listOf(steam(4500.0, "BDT"), shop))?.store)
}
