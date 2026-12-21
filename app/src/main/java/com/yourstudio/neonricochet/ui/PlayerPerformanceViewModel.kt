package com.yourstudio.neonricochet.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.yourstudio.neonricochet.data.GameRunRecord
import com.yourstudio.neonricochet.data.PlayerPerformanceRepository
import com.yourstudio.neonricochet.data.PlayerProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class PlayerPerformanceViewModel(
    private val repository: PlayerPerformanceRepository,
    private val currentUserId: String,
    private val displayName: String?,
    private val countryCode: String,
) : ViewModel() {

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing player profile", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to load player profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val recentRunsState: StateFlow<UiState<List<GameRunRecord>>> = repository.observeRecentRuns(currentUserId)
        .map<List<GameRunRecord>, UiState<List<GameRunRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing recent runs", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to load match history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    fun initializeProfile(
        localBestScore: Int,
        localBestWave: Int,
        selectedSkinKey: String,
        ownedSkinKeys: Collection<String>,
    ) {
        viewModelScope.launch {
            val result = repository.ensureProfileInitialized(
                displayName = displayName,
                countryCode = countryCode,
                localBestScore = localBestScore,
                localBestWave = localBestWave,
                selectedSkinKey = selectedSkinKey,
                ownedSkinKeys = ownedSkinKeys,
            )
            if (result.isFailure) {
                _syncMessage.value = "Offline mode: performance will sync when reconnected."
            }
        }
    }

    fun recordRun(
        score: Int,
        wave: Int,
        maxBalls: Int,
        skinKey: String,
        usedContinue: Boolean,
        ownedSkinKeys: Collection<String>,
    ) {
        viewModelScope.launch {
            val result = repository.recordGameRun(
                score = score,
                wave = wave,
                maxBalls = maxBalls,
                skinKey = skinKey,
                usedContinue = usedContinue,
                displayName = displayName,
                countryCode = countryCode,
                ownedSkinKeys = ownedSkinKeys,
            )
            _syncMessage.value = if (result.isSuccess) {
                "Run saved to cloud!"
            } else {
                "Could not sync run right now."
            }
        }
    }

    fun syncSkins(selectedSkinKey: String, ownedSkinKeys: Collection<String>) {
        viewModelScope.launch {
            repository.syncSkinSelectionAndPurchases(
                selectedSkinKey = selectedSkinKey,
                ownedSkinKeys = ownedSkinKeys,
                displayName = displayName,
                countryCode = countryCode,
            )
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    private companion object {
        const val TAG = "PlayerPerformanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
