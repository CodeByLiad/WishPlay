package com.jinatra.wishplay

import androidx.test.platform.app.InstrumentationRegistry
import com.jinatra.wishplay.data.remote.api.StoreDeals
import com.jinatra.wishplay.data.remote.api.parseEpicFree
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class FreeGamesSourceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun lastListIsKeptWhenTheSourceFails() = runBlocking {
        File(context.cacheDir, "free_games.json").delete()
        var status = 200
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val body = """[{"id":1,"title":"Alpha Giveaway","platforms":"PC, Steam","open_giveaway_url":"https://example.com/a","end_date":"N/A"},
                {"id":2,"title":"Gone","platforms":"PC","open_giveaway_url":"https://example.com/b","end_date":"2020-01-01 00:00:00"}]"""
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status).message("x")
                .body(body.toResponseBody()).build()
        }.build()
        val deals = StoreDeals(client, context)

        assertNull(deals.savedGiveaways())
        assertEquals(2, deals.giveaways()?.size)
        status = 522
        assertNull(deals.giveaways())
        assertEquals(listOf("Alpha"), deals.savedGiveaways()?.map { it.title })
        File(context.cacheDir, "free_games.json").delete()
        Unit
    }

    @Test
    fun epicListsOnlyWhatIsFreeNow() {
        fun game(title: String, price: Int, list: String, share: Int) = """{"id":"$title","title":"$title","productSlug":"$title/home",
            "price":{"totalPrice":{"discountPrice":$price,"originalPrice":1999}},
            "promotions":{"$list":[{"promotionalOffers":[{"endDate":"2099-01-07T16:00:00.000Z","discountSetting":{"discountPercentage":$share}}]}]}}"""
        val games = listOf(
            game("free", 0, "promotionalOffers", 0),
            game("sale", 999, "promotionalOffers", 50),
            game("later", 1999, "upcomingPromotionalOffers", 0)
        ).joinToString(",")
        val found = parseEpicFree("""{"data":{"Catalog":{"searchStore":{"elements":[$games]}}}}""")

        assertEquals(listOf("free"), found.map { it.title })
        assertEquals("$19.99", found.single().worth)
        assertEquals("2099-01-07", found.single().endDate)
        assertEquals("https://store.epicgames.com/en-US/p/free", found.single().claimUrl)
    }
}
