package com.yourstudio.neonricochet.engine

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.lang.ref.WeakReference

enum class RewardedAdStatus {
    IDLE,
    LOADING,
    READY,
    UNAVAILABLE,
}

/**
 * Manages Google Mobile Ads (AdMob) Rewarded Video Ads for Game Over continuation.
 * Initializes strictly on demand when the player taps "Watch Video Ad • Continue"
 * so Android System WebView (Chromium) is never spun up during app startup or gameplay.
 */
class RewardedAdManager(context: Context) {

    private data class PendingShowRequest(
        val activityRef: WeakReference<Activity>,
        val onRewardEarned: () -> Unit,
        val onDismissedWithoutReward: () -> Unit,
        val onUnavailable: (wasLoading: Boolean) -> Unit,
    )

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rewardedAd: RewardedAd? = null
    private var isLoading = false
    private var isInitialized = false
    private var pendingShowRequest: PendingShowRequest? = null

    @Volatile
    var status: RewardedAdStatus = RewardedAdStatus.IDLE
        private set

    var onStatusChanged: ((RewardedAdStatus) -> Unit)? = null

    private val adUnitId: String
        get() = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID.ifBlank { TEST_REWARDED_AD_UNIT_ID }

    fun initializeAndPreload() {
        if (isInitialized) {
            preloadAd()
            return
        }
        isInitialized = true
        updateStatus(RewardedAdStatus.LOADING)
        Thread({
            try {
                MobileAds.initialize(appContext) {
                    mainHandler.post { preloadAd() }
                }
            } catch (_: Throwable) {
                mainHandler.post { handleLoadFailure() }
            }
        }, "MobileAdsInit").apply {
            isDaemon = true
            start()
        }
    }

    fun preloadAd() {
        if (!isInitialized) {
            initializeAndPreload()
            return
        }
        if (rewardedAd != null) {
            updateStatus(RewardedAdStatus.READY)
            return
        }
        if (isLoading) return
        isLoading = true
        updateStatus(RewardedAdStatus.LOADING)

        try {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                adUnitId,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        isLoading = false
                        val pending = pendingShowRequest
                        pendingShowRequest = null
                        val activity = pending?.activityRef?.get()
                        if (pending != null && activity != null && !activity.isFinishing && !activity.isDestroyed) {
                            showLoadedAd(
                                ad = ad,
                                activity = activity,
                                onRewardEarned = pending.onRewardEarned,
                                onDismissedWithoutReward = pending.onDismissedWithoutReward,
                                onUnavailable = pending.onUnavailable,
                            )
                        } else {
                            rewardedAd = ad
                            updateStatus(RewardedAdStatus.READY)
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoading = false
                        rewardedAd = null
                        handleLoadFailure()
                    }
                },
            )
        } catch (_: Throwable) {
            isLoading = false
            rewardedAd = null
            handleLoadFailure()
        }
    }

    fun showContinueAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onUnavailable: (wasLoading: Boolean) -> Unit,
    ) {
        val ad = rewardedAd
        if (ad != null) {
            pendingShowRequest = null
            rewardedAd = null
            showLoadedAd(
                ad = ad,
                activity = activity,
                onRewardEarned = onRewardEarned,
                onDismissedWithoutReward = onDismissedWithoutReward,
                onUnavailable = onUnavailable,
            )
            return
        }

        val alreadyLoading = isLoading || (isInitialized && status == RewardedAdStatus.LOADING)
        pendingShowRequest = PendingShowRequest(
            activityRef = WeakReference(activity),
            onRewardEarned = onRewardEarned,
            onDismissedWithoutReward = onDismissedWithoutReward,
            onUnavailable = onUnavailable,
        )

        if (alreadyLoading) {
            onUnavailable(true)
            return
        }

        if (!isInitialized) {
            initializeAndPreload()
        } else {
            preloadAd()
        }
    }

    fun cancelPendingShow() {
        pendingShowRequest = null
    }

    private fun showLoadedAd(
        ad: RewardedAd,
        activity: Activity,
        onRewardEarned: () -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onUnavailable: (wasLoading: Boolean) -> Unit,
    ) {
        var earnedReward = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                ad.fullScreenContentCallback = null
                updateStatus(RewardedAdStatus.IDLE)
                if (earnedReward) {
                    onRewardEarned()
                } else {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                ad.fullScreenContentCallback = null
                updateStatus(RewardedAdStatus.UNAVAILABLE)
                onUnavailable(false)
            }
        }

        ad.show(activity) {
            earnedReward = true
        }
    }

    private fun handleLoadFailure() {
        updateStatus(RewardedAdStatus.UNAVAILABLE)
        val pending = pendingShowRequest
        pendingShowRequest = null
        pending?.onUnavailable?.invoke(false)
    }

    private fun updateStatus(newStatus: RewardedAdStatus) {
        status = newStatus
        mainHandler.post { onStatusChanged?.invoke(newStatus) }
    }

    companion object {
        // Official Google Mobile Ads Rewarded Video test ad unit ID
        const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    }
}
