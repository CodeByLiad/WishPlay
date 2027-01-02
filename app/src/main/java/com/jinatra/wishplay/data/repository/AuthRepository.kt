package com.jinatra.wishplay.data.repository

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.jinatra.wishplay.data.local.dao.WishlistDao
import com.jinatra.wishplay.data.local.prefs.UserPreferences
import com.jinatra.wishplay.domain.model.AuthUser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

// Web client ID from Firebase Console → Authentication → Google → Web SDK config
// This is the OAuth 2.0 client ID for your web application, NOT the Android one.
// Replace this with the actual value from your Firebase project.
private const val WEB_CLIENT_ID =
    "821356552132-o9janc3riml5nfsamptnp0g3itv0717j.apps.googleusercontent.com"

@Singleton
class AuthRepository @Inject constructor(
    private val userPreferences: UserPreferences,
    private val wishlistDao: WishlistDao,
    private val syncRepository: SyncRepository,
    private val alertScheduler: com.jinatra.wishplay.alerts.AlertScheduler,
    @ApplicationContext private val context: Context
) {
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val credentialManager: CredentialManager = CredentialManager.create(context)

    /** Current signed-in Firebase user, null if guest. */
    val firebaseUser: FirebaseUser? get() = firebaseAuth.currentUser

    val currentUser: Flow<AuthUser> = combine(
        userPreferences.userId,
        userPreferences.userEmail,
        userPreferences.userName,
        userPreferences.userAvatarUrl,
        userPreferences.userRole,
        userPreferences.isPro
    ) { args: Array<Any?> ->
        val id = args[0] as String?
        val email = args[1] as String?
        val name = args[2] as String?
        val avatar = args[3] as String?
        val rawRole = (args[4] as? String) ?: "guest"
        val effectiveEmail = firebaseAuth.currentUser?.email ?: email ?: ""
        val role = if (rawRole == "guest") "guest" else "free"

        if (role == "guest" || (id.isNullOrBlank() && firebaseAuth.currentUser == null)) {
            AuthUser(
                id = "",
                email = "List stored on this phone only",
                name = "Guest",
                avatarUrl = null,
                role = "guest",
                isPro = false
            )
        } else {
            AuthUser(
                id = id ?: firebaseAuth.currentUser?.uid ?: "",
                email = effectiveEmail,
                name = name ?: firebaseAuth.currentUser?.displayName ?: "You",
                avatarUrl = avatar ?: firebaseAuth.currentUser?.photoUrl?.toString(),
                role = role,
                isPro = false
            )
        }
    }

    /** Shows Google's account picker and returns what Firebase needs from the chosen account. */
    private suspend fun googleCredential(activityContext: Context): com.google.firebase.auth.AuthCredential {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(WEB_CLIENT_ID)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        val credential = credentialManager.getCredential(context = activityContext, request = request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Unexpected credential type"
        }
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null)
    }

    /**
     * Signs the user in with Google using Android Credential Manager.
     * Obtains a Google ID token, exchanges it for a Firebase credential,
     * then upserts the Firestore profile and persists the session locally.
     *
     * [activityContext] must be an Activity context to show the account picker.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<AuthUser> =
        withContext(Dispatchers.Main) {
            try {
                val firebaseCredential = googleCredential(activityContext)
                val authResult = firebaseAuth
                    .signInWithCredential(firebaseCredential)
                    .await()

                val fbUser = authResult.user
                    ?: return@withContext Result.failure(Exception("Firebase sign-in returned null user"))

                // 4. Persist user profile to Firestore (upsert — merge: true)
                withContext(Dispatchers.IO) {
                    upsertFirestoreProfile(fbUser)
                }

                val email = fbUser.email ?: ""
                val isPro = false
                val role = "free"

                // 6. Save to local prefs
                userPreferences.setUserData(
                    id = fbUser.uid,
                    email = email,
                    name = fbUser.displayName ?: "You",
                    avatarUrl = fbUser.photoUrl?.toString(),
                    role = role,
                    isProUser = isPro
                )

                // 7. Merge guest wishlist into cloud account
                withContext(Dispatchers.IO) {
                    syncRepository.mergeGuestListOnSignIn(fbUser.uid)
                }

                val user = AuthUser(
                    id = fbUser.uid,
                    email = email,
                    name = fbUser.displayName ?: "You",
                    avatarUrl = fbUser.photoUrl?.toString(),
                    role = role,
                    isPro = isPro
                )
                Result.success(user)

            } catch (e: GetCredentialCancellationException) {
                Result.failure(Exception("Sign-in cancelled"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Signs the user out of both Firebase Auth and Credential Manager,
     * then clears the local session.
     */
    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            firebaseAuth.signOut()
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
            userPreferences.clearUserData()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Deletes the user's Firestore data and Firebase Auth account,
     * then wipes the local Room database and preferences.
     *
     * Firebase deletes an account only right after a sign-in, so the player confirms with Google
     * first. Cancelling there leaves everything as it was.
     */
    suspend fun deleteAccount(activityContext: Context): Result<Unit> {
        return try {
            val fbUser = firebaseAuth.currentUser ?: return Result.failure(Exception("Not signed in"))
            val credential = withContext(Dispatchers.Main) { googleCredential(activityContext) }
            withContext(Dispatchers.IO) {
                fbUser.reauthenticate(credential).await()
                deleteFirestoreUserData(fbUser.uid)
                fbUser.delete().await()

                wishlistDao.getAllWishlistItems().forEach { alertScheduler.cancelAlertsForGame(it.gameId) }
                wishlistDao.clearAllWishlist()
                wishlistDao.clearLibrary()
                userPreferences.clearUserData()
                com.jinatra.wishplay.widget.NextDropWidgetUpdater.updateWidget(context)
            }
            Result.success(Unit)
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception("Nothing was deleted: the sign-in check was cancelled"))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─────────────────────────── Firestore helpers ───────────────────────────

    private suspend fun upsertFirestoreProfile(user: FirebaseUser) {
        val profileData = mapOf(
            "uid" to user.uid,
            "email" to (user.email ?: ""),
            "displayName" to (user.displayName ?: ""),
            "photoUrl" to (user.photoUrl?.toString() ?: ""),
            "updatedAt" to com.google.firebase.Timestamp.now()
        )
        firestore.collection("users")
            .document(user.uid)
            .set(profileData, com.google.firebase.firestore.SetOptions.merge())
            .await()
    }

    private suspend fun deleteFirestoreUserData(uid: String) {
        // Delete wishlist sub-collection items
        val wishlistRef = firestore.collection("users").document(uid).collection("wishlist")
        val items = wishlistRef.get().await()
        for (doc in items.documents) {
            doc.reference.delete().await()
        }
        // Delete entitlements
        val entRef = firestore.collection("users").document(uid).collection("entitlements")
        val ents = entRef.get().await()
        for (doc in ents.documents) {
            doc.reference.delete().await()
        }
        // Delete profile doc
        firestore.collection("users").document(uid).delete().await()
    }
}
