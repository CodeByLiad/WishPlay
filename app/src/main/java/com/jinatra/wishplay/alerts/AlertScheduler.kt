package com.jinatra.wishplay.alerts

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.jinatra.wishplay.data.local.dao.AlertDao
import com.jinatra.wishplay.data.local.entity.ScheduledAlertEntity
import com.jinatra.wishplay.domain.model.Game
import com.jinatra.wishplay.domain.model.releaseGroups
import com.jinatra.wishplay.domain.model.reminderLeads
import com.jinatra.wishplay.domain.model.stillWorthShowing
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlertScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alertDao: AlertDao
) {
    private val workManager = WorkManager.getInstance(context)

    suspend fun scheduleAlertsForGame(
        game: Game,
        leadPreference: String = "1 week",
        alertReleaseEnabled: Boolean = true,
        alertCountdownEnabled: Boolean = true
    ) {
        // A release alert that was due while the phone was off or restarting has not been shown yet.
        val missed = alertDao.getPendingAlertsForGame(game.id)
            .filter { it.alertType == "RELEASE" && it.targetTimeMillis <= System.currentTimeMillis() }
            .map { it.id }.toSet()
        // Always clear stale reminders, including dates that have returned to TBA.
        cancelAlertsForGame(game.id)
        if (!game.alertEnabled) return
        game.reminderPlatforms.releaseGroups().forEach { (date, ports) ->
                scheduleReleaseGroup(game, LocalDate.parse(date), ports.joinToString(", "),
                    leadPreference, alertReleaseEnabled, alertCountdownEnabled, missed)
            }
    }

    private suspend fun scheduleReleaseGroup(
        game: Game,
        targetDate: LocalDate,
        platformsText: String,
        leadPreference: String,
        alertReleaseEnabled: Boolean,
        alertCountdownEnabled: Boolean,
        missed: Set<String>
    ) {
        val scheduledList = mutableListOf<ScheduledAlertEntity>()

        // 1. Release day alert (9:00 AM)
        if (alertReleaseEnabled && game.alertEnabled) {
            val releaseTime = targetDate.atTime(9, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            val late = "alert_release_${game.id}_$targetDate" in missed && stillWorthShowing(targetDate)
            val releaseDelay = if (late) 0L else releaseTime - System.currentTimeMillis()
            if (releaseDelay > 0 || late) {
                val inputData = Data.Builder()
                    .putString("alert_id", "alert_release_${game.id}_${targetDate}")
                    .putString("game_id", game.id)
                    .putString("game_title", game.title)
                    .putString("alert_type", "RELEASE")
                    .putString("platforms_text", platformsText)
                    .build()

                val workRequest = OneTimeWorkRequestBuilder<AlertNotificationWorker>()
                    .setInitialDelay(releaseDelay, TimeUnit.MILLISECONDS)
                    .setInputData(inputData)
                    .addTag("alert_game_${game.id}")
                    .addTag("alert_type_RELEASE")
                    .build()

                workManager.enqueueUniqueWork(
                    "alert_release_${game.id}_${targetDate}",
                    ExistingWorkPolicy.REPLACE,
                    workRequest
                )

                scheduledList.add(
                    ScheduledAlertEntity(
                        id = "alert_release_${game.id}_${targetDate}",
                        gameId = game.id,
                        alertType = "RELEASE",
                        targetTimeMillis = releaseTime
                    )
                )
            }
        }

        // 2. Countdown reminders (9:00 AM, once for each chosen lead)
        if (alertCountdownEnabled && game.alertEnabled) {
            reminderLeads(leadPreference).forEach { (lead, leadDays) ->
                val countdownTime = targetDate.minusDays(leadDays).atTime(9, 0)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val countdownDelay = countdownTime - System.currentTimeMillis()
                if (countdownDelay <= 0) return@forEach
                val id = "alert_countdown_${game.id}_${targetDate}_$leadDays"
                val inputData = Data.Builder()
                    .putString("alert_id", id)
                    .putString("game_id", game.id)
                    .putString("game_title", game.title)
                    .putString("alert_type", "COUNTDOWN")
                    .putString("platforms_text", platformsText)
                    .putString("lead_phrase", lead)
                    .build()
                val workRequest = OneTimeWorkRequestBuilder<AlertNotificationWorker>()
                    .setInitialDelay(countdownDelay, TimeUnit.MILLISECONDS)
                    .setInputData(inputData)
                    .addTag("alert_game_${game.id}")
                    .addTag("alert_type_COUNTDOWN")
                    .build()
                workManager.enqueueUniqueWork(id, ExistingWorkPolicy.REPLACE, workRequest)
                scheduledList.add(ScheduledAlertEntity(id = id, gameId = game.id, alertType = "COUNTDOWN", targetTimeMillis = countdownTime))
            }
        }

        if (scheduledList.isNotEmpty()) {
            alertDao.insertScheduledAlerts(scheduledList)
        }
    }

    suspend fun cancelAlertsForGame(gameId: String) {
        workManager.cancelAllWorkByTag("alert_game_$gameId")
        alertDao.deleteAlertsForGame(gameId)
    }
}
