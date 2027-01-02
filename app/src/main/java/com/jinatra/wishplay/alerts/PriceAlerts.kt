package com.jinatra.wishplay.alerts

import android.content.Context
import com.jinatra.wishplay.data.local.dao.AlertDao
import com.jinatra.wishplay.data.local.dao.WishlistDao
import com.jinatra.wishplay.data.local.entity.RecentAlertEntity
import com.jinatra.wishplay.data.remote.api.StoreDeals
import com.jinatra.wishplay.data.remote.api.bestPrice
import com.jinatra.wishplay.data.repository.toDomainModel
import com.jinatra.wishplay.data.repository.toPriceJson
import com.jinatra.wishplay.domain.model.priceNews
import com.jinatra.wishplay.notifications.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Looks up the price of every game the player asked about, and says so when it has fallen. */
@Singleton
class PriceAlerts @Inject constructor(
    private val wishlistDao: WishlistDao,
    private val alertDao: AlertDao,
    private val deals: StoreDeals,
    @ApplicationContext private val context: Context
) {
    suspend fun check() {
        for (item in wishlistDao.getWishlistSync()) {
            if (item.wishlistItem?.priceAlertEnabled != true) continue
            val game = item.toDomainModel()
            if (game.isCustom || "PC" !in game.platforms) continue
            val offers = deals.offers(game) ?: continue
            val price = bestPrice(offers) ?: continue
            val news = priceNews(game.price, price, game.targetPrice)
            wishlistDao.updatePrice(game.id, price.toPriceJson())
            if (news == null) continue
            val was = price.was ?: game.price?.now ?: continue
            NotificationHelper.postPriceDropNotification(context, game.id, game.title, price.now, was, price.store)
            alertDao.insertRecentAlert(
                RecentAlertEntity(
                    id = UUID.randomUUID().toString(), gameId = game.id, type = "PRICE_DROP",
                    title = "${game.title} is cheaper", subtitle = "${price.now} on ${price.store}, was $was"
                )
            )
        }
    }
}
