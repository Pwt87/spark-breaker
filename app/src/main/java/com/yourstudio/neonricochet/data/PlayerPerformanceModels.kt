package com.yourstudio.neonricochet.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.yourstudio.neonricochet.model.GameSkin

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val countryCode: String = "US",
    val bestScore: Long = 0L,
    val bestWave: Long = 0L,
    val gamesPlayed: Long = 0L,
    val totalScore: Long = 0L,
    val totalWaves: Long = 0L,
    val selectedSkin: String = GameSkin.DEFAULT.storageKey,
    val ownedSkins: List<String> = GameSkin.FREE_SKINS.map { it.storageKey },
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val averageScore: Long
        get() = if (gamesPlayed > 0L) totalScore / gamesPlayed else 0L
}

@Keep
@IgnoreExtraProperties
data class GameRunRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val score: Long = 0L,
    val wave: Long = 1L,
    val maxBalls: Long = 8L,
    val skinKey: String = GameSkin.DEFAULT.storageKey,
    val usedContinue: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
