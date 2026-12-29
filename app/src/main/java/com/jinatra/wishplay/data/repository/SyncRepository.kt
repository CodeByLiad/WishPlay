package com.jinatra.wishplay.data.repository

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.jinatra.wishplay.data.local.dao.WishlistDao
import com.jinatra.wishplay.data.local.entity.GameEntity
import com.jinatra.wishplay.data.local.entity.LibraryEntryEntity
import com.jinatra.wishplay.domain.model.PlayStatus
import com.jinatra.wishplay.data.local.entity.WishlistItemEntity
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.domain.model.SyncState
import com.jinatra.wishplay.domain.model.SyncSummary
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore data model for a wishlist item stored under:
 * /users/{uid}/wishlist/{gameId}
 */
data class CloudWishlistItem(
    val gameId: String = "",
    val igdbId: Long? = null,
    val customTitle: String? = null,
    val platformsJson: String = "{}",
    val notes: String? = null,
    val alertOn: Boolean = true,
    val priceAlertOn: Boolean = false,
    val orderIndex: Int = 0,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val trackedPlatformsJson: String? = null,
    val title: String? = null,
    val coverUrl: String? = null,
    val releaseEvidenceJson: String = "{}",
    /** Play status and ownership; absent for games that were never touched. */
    val libraryJson: String? = null
) {
    /** Convert to Firestore map for set/merge operations. */
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "gameId" to gameId,
        "igdbId" to igdbId,
        "customTitle" to customTitle,
        "platformsJson" to platformsJson,
        "notes" to notes,
        "alertOn" to alertOn,
        "priceAlertOn" to priceAlertOn,
        "orderIndex" to orderIndex,
        "updatedAt" to updatedAt,
        "deletedAt" to deletedAt,
        "trackedPlatformsJson" to trackedPlatformsJson,
        "title" to title,
        "coverUrl" to coverUrl,
        "releaseEvidenceJson" to releaseEvidenceJson,
        "serverTs" to Timestamp.now()
    ) + (libraryJson?.let { mapOf("libraryJson" to it) } ?: emptyMap())

    companion object {
        fun fromFirestoreMap(map: Map<String, Any?>, docId: String): CloudWishlistItem =
            CloudWishlistItem(
                gameId = docId,
                igdbId = (map["igdbId"] as? Long),
                customTitle = map["customTitle"] as? String,
                platformsJson = (map["platformsJson"] as? String) ?: "{}",
                notes = map["notes"] as? String,
                alertOn = (map["alertOn"] as? Boolean) ?: true,
                priceAlertOn = (map["priceAlertOn"] as? Boolean) ?: false,
                orderIndex = ((map["orderIndex"] as? Long) ?: 0L).toInt(),
                updatedAt = (map["updatedAt"] as? Long) ?: 0L,
                deletedAt = map["deletedAt"] as? Long,
                trackedPlatformsJson = map["trackedPlatformsJson"] as? String,
                title = map["title"] as? String,
                coverUrl = map["coverUrl"] as? String,
                releaseEvidenceJson = map["releaseEvidenceJson"] as? String ?: "{}",
                libraryJson = map["libraryJson"] as? String
            )
    }
}

@Singleton
class SyncRepository @Inject constructor(
    private val wishlistDao: WishlistDao,
    private val userPreferences: UserPreferences,
    private val wishlistRepository: WishlistRepository,
    private val alertScheduler: com.jinatra.wishplay.alerts.AlertScheduler,
    @ApplicationContext private val context: Context
) {
    private val _syncState = MutableStateFlow(SyncState.IDLE)
    val syncState: Flow<SyncState> = _syncState.asStateFlow()

    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()

    /**
     * Two-way sync between local Room DB and Firestore.
     *
     * Push: any item with syncStatus != "SYNCED" is written to Firestore.
     * Pull: Firestore items updated after [lastSyncedTime] are reconciled locally.
     */
    suspend fun syncWishlist(forceFull: Boolean = false): Result<SyncSummary> =
        withContext(Dispatchers.IO) {
            val role = userPreferences.userRole.first()
            val uid = firebaseAuth.currentUser?.uid
                ?: userPreferences.userId.first()

            if (role == "guest" || uid.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Guest mode — cloud sync unavailable")
                )
            }

            _syncState.value = SyncState.SYNCING
            userPreferences.setSyncState("SYNCING")

            try {
                val lastSynced = if (forceFull) 0L else userPreferences.lastSyncedTime.first()
                val wishlistRef = firestore
                    .collection("users")
                    .document(uid)
                    .collection("wishlist")

                // ──────── 1. PUSH pending local items to Firestore ────────
                val pendingItems = wishlistDao.getPendingSyncItems()
                var pushedCount = 0

                for (item in pendingItems) {
                    val game = wishlistDao.getGameById(item.gameId)?.game
                    val cloud = CloudWishlistItem(
                        gameId = item.gameId,
                        igdbId = game?.igdbId,
                        customTitle = if (game?.isCustom == true) game.title else null,
                        platformsJson = game?.platformsJson ?: "{}",
                        notes = game?.customNotes,
                        alertOn = item.alertEnabled,
                        priceAlertOn = item.priceAlertEnabled,
                        orderIndex = item.orderIndex,
                        updatedAt = item.updatedAt,
                        deletedAt = item.deletedAt,
                        trackedPlatformsJson = item.trackedPlatformsJson,
                        title = game?.title,
                        coverUrl = game?.coverUrl,
                        releaseEvidenceJson = game?.releaseEvidenceJson ?: "{}",
                        libraryJson = wishlistDao.getLibraryEntry(item.gameId)?.toCloudJson()
                    )

                    wishlistRef.document(item.gameId)
                        .set(cloud.toFirestoreMap(), SetOptions.merge())
                        .await()

                    // Purge hard-deleted items locally after server confirms
                    if (item.deletedAt != null) {
                        wishlistDao.purgeDeletedItem(item.gameId)
                    } else {
                        wishlistDao.updateSyncStatus(item.gameId, "SYNCED")
                    }
                    pushedCount++
                }

                // ──────── 2. PULL cloud items updated since lastSynced ────────
                val query = if (lastSynced > 0L) {
                    wishlistRef.whereGreaterThanOrEqualTo("updatedAt", lastSynced)
                } else {
                    wishlistRef
                }

                val snapshot = query.get().await()
                var pulledCount = 0
                var deletedCount = 0

                for (doc in snapshot.documents) {
                    val remoteItem = CloudWishlistItem.fromFirestoreMap(
                        doc.data ?: continue, doc.id
                    )

                    if (remoteItem.deletedAt != null) {
                        wishlistDao.removeWishlistItem(remoteItem.gameId)
                        alertScheduler.cancelAlertsForGame(remoteItem.gameId)
                        deletedCount++
                        continue
                    }

                    // Ensure game entity exists locally
                    val localGame = wishlistDao.getGameById(remoteItem.gameId)
                    if (localGame == null) {
                        val isCustom = remoteItem.customTitle != null
                        val newGame = GameEntity(
                            id = remoteItem.gameId,
                            title = remoteItem.title ?: remoteItem.customTitle
                                ?: "Game ${remoteItem.gameId.uppercase()}",
                            developer = if (isCustom) null else "WishPlay Cloud",
                            hueHex = if (isCustom) "#8A5A00" else "#1F7A6E",
                            shapeKey = if (isCustom) "c9" else "c12",
                            platformsJson = remoteItem.platformsJson,
                            about = if (isCustom) "Custom game synced from cloud."
                            else "Synced from your WishPlay account.",
                            isCustom = isCustom,
                            customNotes = remoteItem.notes,
                            igdbId = remoteItem.igdbId,
                            coverUrl = remoteItem.coverUrl,
                            releaseEvidenceJson = remoteItem.releaseEvidenceJson
                        )
                        wishlistDao.insertGame(newGame)
                    }

                    wishlistDao.insertWishlistItem(
                        WishlistItemEntity(
                            gameId = remoteItem.gameId,
                            alertEnabled = remoteItem.alertOn,
                            priceAlertEnabled = remoteItem.priceAlertOn,
                            orderIndex = remoteItem.orderIndex,
                            addedAt = remoteItem.updatedAt,
                            updatedAt = remoteItem.updatedAt,
                            deletedAt = null,
                            syncStatus = "SYNCED",
                            trackedPlatformsJson = remoteItem.trackedPlatformsJson
                        )
                    )
                    remoteItem.libraryJson?.let { libraryFromCloud(remoteItem.gameId, it) }?.let { remote ->
                        val local = wishlistDao.getLibraryEntry(remoteItem.gameId)
                        if (local == null || remote.updatedAt > local.updatedAt) wishlistDao.saveLibraryEntry(remote)
                    }
                    wishlistRepository.scheduleAlertsIfAvailable(remoteItem.gameId)
                    pulledCount++
                }

                val now = System.currentTimeMillis()
                userPreferences.setLastSyncedTime(now)
                userPreferences.setSyncState("IDLE")
                _syncState.value = SyncState.SUCCESS
                com.jinatra.wishplay.widget.NextDropWidgetUpdater.updateWidget(context)

                Result.success(
                    SyncSummary(
                        pushedCount = pushedCount,
                        pulledCount = pulledCount,
                        deletedCount = deletedCount,
                        lastSyncedMillis = now
                    )
                )
            } catch (e: Exception) {
                userPreferences.setSyncState("ERROR")
                _syncState.value = SyncState.ERROR
                Result.failure(e)
            }
        }

    /**
     * Called when a guest user signs in for the first time.
     * Marks all local items as PENDING_INSERT then does a full two-way sync
     * so no games are lost on the transition from guest → account.
     */
    suspend fun mergeGuestListOnSignIn(uid: String): Result<SyncSummary> =
        withContext(Dispatchers.IO) {
            val allLocal = wishlistDao.getAllWishlistItems()
            for (item in allLocal) {
                if (item.deletedAt == null) {
                    wishlistDao.updateSyncStatus(item.gameId, "PENDING_INSERT")
                }
            }
            syncWishlist(forceFull = true)
        }
}

internal fun LibraryEntryEntity.toCloudJson(): String = buildJsonObject {
    put("status", status)
    put("timesBeaten", timesBeaten)
    put("hoursPlayed", hoursPlayed)
    put("rating", rating)
    put("notes", notes)
    put("owned", Json.parseToJsonElement(ownedJson))
    put("updatedAt", updatedAt)
}.toString()

/** Null when the cloud value is unreadable, so a bad document never replaces what is on the phone. */
internal fun libraryFromCloud(gameId: String, json: String): LibraryEntryEntity? = runCatching {
    val o = Json.parseToJsonElement(json).jsonObject
    fun text(key: String) = o[key]?.jsonPrimitive?.content
    fun number(key: String) = text(key)?.toIntOrNull() ?: 0
    LibraryEntryEntity(
        gameId = gameId,
        status = PlayStatus.valueOf(text("status")!!).name,
        timesBeaten = number("timesBeaten").coerceIn(0, 999),
        hoursPlayed = number("hoursPlayed").coerceIn(0, 100_000),
        rating = number("rating").coerceIn(0, 5),
        notes = text("notes").orEmpty().take(20_000),
        ownedJson = (o["owned"] ?: JsonArray(emptyList())).toString(),
        updatedAt = text("updatedAt")!!.toLong()
    )
}.getOrNull()
