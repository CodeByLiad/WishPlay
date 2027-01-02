package com.jinatra.wishplay.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jinatra.wishplay.data.local.dao.AlertDao
import com.jinatra.wishplay.data.local.dao.WishlistDao
import com.jinatra.wishplay.data.local.entity.RecentAlertEntity
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.data.remote.api.WishPlayApiService
import com.jinatra.wishplay.domain.model.DateChange
import com.jinatra.wishplay.domain.model.dateChange
import com.jinatra.wishplay.domain.model.mergeCheckedDates
import com.jinatra.wishplay.data.repository.toDomainModel
import com.jinatra.wishplay.notifications.NotificationHelper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DailyCheckWorkerEntryPoint {
    fun wishlistDao(): WishlistDao
    fun alertDao(): AlertDao
    fun alertScheduler(): AlertScheduler
    fun apiService(): WishPlayApiService
    fun userPreferences(): UserPreferences
    fun storeDeals(): com.jinatra.wishplay.data.remote.api.StoreDeals
    fun priceAlerts(): PriceAlerts
}

class DailyCheckWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val entryPoint: DailyCheckWorkerEntryPoint? by lazy {
        try {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                DailyCheckWorkerEntryPoint::class.java
            )
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun doWork(): Result {
        val ep = entryPoint ?: return Result.retry()
        val wishlistDao = ep.wishlistDao()
        val alertDao = ep.alertDao()
        val alertScheduler = ep.alertScheduler()
        val apiService = ep.apiService()
        val userPreferences = ep.userPreferences()

        val alertChangesEnabled = userPreferences.alertChanges.first()
        val alertPriceEnabled = userPreferences.alertPrice.first()
        val reminderLead = userPreferences.reminderLead.first()
        val alertRelease = userPreferences.alertRelease.first()
        val alertCountdown = userPreferences.alertCountdown.first()

        if (userPreferences.alertFree.first()) {
            ep.storeDeals().giveaways()?.let { current ->
                val seen = userPreferences.seenGiveaways.first()
                val fresh = current.filter { it.id.toString() !in seen }
                if (fresh.isNotEmpty()) NotificationHelper.postFreeGamesNotification(context, fresh.map { it.title })
                userPreferences.setSeenGiveaways(current.map { it.id.toString() }.toSet())
            }
        }

        val wishlist = wishlistDao.getWishlistSync()

        for (item in wishlist) {
            val gameEntity = item.game
            if (gameEntity.isCustom) continue // PRD: Custom games use only the user's date; no daily check.

            val freshDto = try {
                apiService.getGameDetails(gameEntity.id, gameEntity.title)
            } catch (_: Exception) {
                null
            } ?: continue

            val known = item.toDomainModel()
            val oldPlatformsMap = known.platforms
            val newPlatformsMap = mergeCheckedDates(oldPlatformsMap, known.releaseEvidence, freshDto.platforms, freshDto.releaseEvidence)
            val evidence = known.releaseEvidence + freshDto.releaseEvidence
            val change = dateChange(oldPlatformsMap, newPlatformsMap)
            val updatedGameEntity = gameEntity.copy(
                platformsJson = JSONObject().apply { newPlatformsMap.forEach { (p, d) -> put(p, d ?: JSONObject.NULL) } }.toString(),
                releaseEvidenceJson = Json.encodeToString(evidence),
                coverUrl = freshDto.coverUrl ?: gameEntity.coverUrl,
                movedFromDate = if (change == DateChange.LATER || change == DateChange.EARLIER)
                    known.earliestDate ?: gameEntity.movedFromDate else gameEntity.movedFromDate
            )
            if (updatedGameEntity != gameEntity) wishlistDao.insertGame(updatedGameEntity)

            // 1. Check Date Change (delays, earlier launches, first dates, or moved back to TBA)
            if (oldPlatformsMap != newPlatformsMap) {
                val updatedGame = item.copy(game = updatedGameEntity).toDomainModel()

                // Reschedule reminders
                alertScheduler.scheduleAlertsForGame(
                    game = updatedGame,
                    leadPreference = reminderLead,
                    alertReleaseEnabled = alertRelease,
                    alertCountdownEnabled = alertCountdown
                )

                // Post date change notification if alerts enabled
                val changedPorts = (oldPlatformsMap.keys + newPlatformsMap.keys)
                    .filter { oldPlatformsMap[it] != newPlatformsMap[it] }
                    .filter { updatedGame.trackedPlatforms == null || it in updatedGame.trackedPlatforms }
                val kind = dateChange(oldPlatformsMap.filterKeys { it in changedPorts }, newPlatformsMap.filterKeys { it in changedPorts })
                if (alertChangesEnabled && item.wishlistItem?.alertEnabled != false && kind != null) {
                    val oldDisplay = changedPorts.joinToString(", ") { "$it: ${oldPlatformsMap[it] ?: "TBA"}" }
                    val newDisplay = changedPorts.joinToString(", ") { "$it: ${newPlatformsMap[it] ?: "TBA"}" }
                    NotificationHelper.postDateChangeNotification(
                        context = context,
                        gameId = updatedGameEntity.id,
                        gameTitle = updatedGameEntity.title,
                        headline = kind.headline,
                        oldDate = oldDisplay,
                        newDate = newDisplay
                    )

                    alertDao.insertRecentAlert(
                        RecentAlertEntity(
                            id = UUID.randomUUID().toString(),
                            gameId = updatedGameEntity.id,
                            type = "DELAY",
                            title = "${updatedGameEntity.title} ${kind.headline}",
                            subtitle = "Was $oldDisplay, now $newDisplay. Your reminders moved with it.",
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            }
        }

        if (alertPriceEnabled) ep.priceAlerts().check()
        com.jinatra.wishplay.widget.NextDropWidgetUpdater.updateWidget(context)

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "wishplay_daily_check"

        fun enqueuePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<DailyCheckWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
