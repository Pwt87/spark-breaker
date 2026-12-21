package com.yourstudio.neonricochet.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.yourstudio.neonricochet.model.GameSkin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class PlayerPerformanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeDisplayName(raw: String?): String =
        raw?.trim()?.take(60)?.takeIf { it.isNotEmpty() } ?: "Neon Gamer"

    private fun sanitizeCountryCode(raw: String?): String =
        raw?.trim()?.uppercase()?.take(8)?.takeIf { it.length >= 2 } ?: "US"

    private fun sanitizeSkinKey(raw: String?): String =
        GameSkin.fromStorageKey(raw).storageKey

    private fun sanitizeOwnedSkins(keys: Collection<String>): List<String> {
        val allowed = GameSkin.entries.map { it.storageKey }.toSet()
        val combined = LinkedHashSet<String>()
        for (free in GameSkin.FREE_SKINS) combined.add(free.storageKey)
        for (key in keys) {
            if (key in allowed) combined.add(key)
        }
        return combined.take(16)
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for profile observer." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            PlayerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeRecentRuns(userId: String): Flow<List<GameRunRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for runs observer." }
        val path = "users/$uid/runs"
        emitAll(
            db.collection("users").document(uid).collection("runs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GameRunRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun ensureProfileInitialized(
        displayName: String?,
        countryCode: String,
        localBestScore: Int,
        localBestWave: Int,
        selectedSkinKey: String,
        ownedSkinKeys: Collection<String>,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val safeName = sanitizeDisplayName(displayName)
            val safeCountry = sanitizeCountryCode(countryCode)
            val safeSkin = sanitizeSkinKey(selectedSkinKey)
            val safeOwned = sanitizeOwnedSkins(ownedSkinKeys)

            if (!snapshot.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "countryCode" to safeCountry,
                    "bestScore" to localBestScore.coerceIn(0, 100_000_000).toLong(),
                    "bestWave" to localBestWave.coerceIn(0, 100_000).toLong(),
                    "gamesPlayed" to 0L,
                    "totalScore" to 0L,
                    "totalWaves" to 0L,
                    "selectedSkin" to safeSkin,
                    "ownedSkins" to safeOwned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
            } else {
                val existingProfile = snapshot.toObject(
                    PlayerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                val mergedOwned = sanitizeOwnedSkins(
                    (existingProfile?.ownedSkins.orEmpty()) + safeOwned,
                )
                val mergedBestScore = max(
                    existingProfile?.bestScore ?: 0L,
                    localBestScore.coerceIn(0, 100_000_000).toLong(),
                )
                val mergedBestWave = max(
                    existingProfile?.bestWave ?: 0L,
                    localBestWave.coerceIn(0, 100_000).toLong(),
                )
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "countryCode" to safeCountry,
                        "bestScore" to mergedBestScore,
                        "bestWave" to mergedBestWave,
                        "ownedSkins" to mergedOwned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordGameRun(
        score: Int,
        wave: Int,
        maxBalls: Int,
        skinKey: String,
        usedContinue: Boolean,
        displayName: String?,
        countryCode: String,
        ownedSkinKeys: Collection<String>,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/runs"
        return try {
            val uid = requireUserId()
            val safeScore = score.coerceIn(0, 100_000_000).toLong()
            val safeWave = wave.coerceIn(1, 100_000).toLong()
            val safeBalls = maxBalls.coerceIn(1, 10_000).toLong()
            val safeSkin = sanitizeSkinKey(skinKey)
            val safeName = sanitizeDisplayName(displayName)
            val safeCountry = sanitizeCountryCode(countryCode)
            val safeOwned = sanitizeOwnedSkins(ownedSkinKeys)

            val userRef = db.collection("users").document(uid)
            val runRef = userRef.collection("runs").document()
            docPath = runRef.path

            val runPayload = mapOf(
                "userId" to uid,
                "score" to safeScore,
                "wave" to safeWave,
                "maxBalls" to safeBalls,
                "skinKey" to safeSkin,
                "usedContinue" to usedContinue,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            runRef.set(runPayload).await()

            docPath = userRef.path
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val createProfile = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "countryCode" to safeCountry,
                    "bestScore" to safeScore,
                    "bestWave" to safeWave,
                    "gamesPlayed" to 1L,
                    "totalScore" to safeScore,
                    "totalWaves" to safeWave,
                    "selectedSkin" to safeSkin,
                    "ownedSkins" to safeOwned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(createProfile).await()
            } else {
                val prev = snapshot.toObject(
                    PlayerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                val newBestScore = max(prev?.bestScore ?: 0L, safeScore).coerceAtMost(100_000_000L)
                val newBestWave = max(prev?.bestWave ?: 0L, safeWave).coerceAtMost(100_000L)
                val newGames = ((prev?.gamesPlayed ?: 0L) + 1L).coerceAtMost(1_000_000L)
                val newTotalScore = ((prev?.totalScore ?: 0L) + safeScore).coerceAtMost(10_000_000_000L)
                val newTotalWaves = ((prev?.totalWaves ?: 0L) + safeWave).coerceAtMost(10_000_000L)
                val mergedOwned = sanitizeOwnedSkins((prev?.ownedSkins.orEmpty()) + safeOwned)

                userRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "countryCode" to safeCountry,
                        "bestScore" to newBestScore,
                        "bestWave" to newBestWave,
                        "gamesPlayed" to newGames,
                        "totalScore" to newTotalScore,
                        "totalWaves" to newTotalWaves,
                        "selectedSkin" to safeSkin,
                        "ownedSkins" to mergedOwned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSkinSelectionAndPurchases(
        selectedSkinKey: String,
        ownedSkinKeys: Collection<String>,
        displayName: String?,
        countryCode: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val safeSkin = sanitizeSkinKey(selectedSkinKey)
            val safeCountry = sanitizeCountryCode(countryCode)
            val safeOwned = sanitizeOwnedSkins(ownedSkinKeys)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val createProfile = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizeDisplayName(displayName),
                    "countryCode" to safeCountry,
                    "bestScore" to 0L,
                    "bestWave" to 0L,
                    "gamesPlayed" to 0L,
                    "totalScore" to 0L,
                    "totalWaves" to 0L,
                    "selectedSkin" to safeSkin,
                    "ownedSkins" to safeOwned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(createProfile).await()
            } else {
                val prev = snapshot.toObject(
                    PlayerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                val mergedOwned = sanitizeOwnedSkins((prev?.ownedSkins.orEmpty()) + safeOwned)
                userRef.update(
                    mapOf(
                        "selectedSkin" to safeSkin,
                        "ownedSkins" to mergedOwned,
                        "countryCode" to safeCountry,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
