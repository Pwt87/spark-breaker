package com.yourstudio.neonricochet.model

import kotlin.random.Random

enum class VoidDrainUpdate {
    NONE,
    STARTED,
    DRAINING,
    ENDED
}

/**
 * Manages the "Void Drain" anomaly event.
 * When Void Drain occurs, the player's ball count decreases each wave (-1 ball/wave)
 * instead of increasing until the anomaly subsides or is purged by a Prism Blast.
 */
class VoidDrainEventManager(
    private val minBallCount: Int = 2,
    private val minWaveToTrigger: Int = 3,
    private val triggerChance: Float = 0.34f
) {
    var activeWavesRemaining: Int = 0
        private set

    var cooldownWaves: Int = 0
        private set

    val isActive: Boolean get() = activeWavesRemaining > 0

    data class WaveTransitionResult(
        val newBallCount: Int,
        val ballDelta: Int,
        val eventUpdate: VoidDrainUpdate,
        val wavesRemaining: Int
    )

    fun onWaveCompleted(
        nextWave: Int,
        currentBallCount: Int,
        random: Random = Random.Default
    ): WaveTransitionResult {
        if (activeWavesRemaining > 0) {
            val nextBalls = (currentBallCount - 1).coerceAtLeast(minBallCount)
            activeWavesRemaining--
            val update = if (activeWavesRemaining == 0) {
                cooldownWaves = random.nextInt(3, 6)
                VoidDrainUpdate.ENDED
            } else {
                VoidDrainUpdate.DRAINING
            }
            return WaveTransitionResult(
                newBallCount = nextBalls,
                ballDelta = nextBalls - currentBallCount,
                eventUpdate = update,
                wavesRemaining = activeWavesRemaining
            )
        }

        if (cooldownWaves > 0) {
            cooldownWaves--
        }

        // Roll for Void Drain anomaly starting at minWaveToTrigger when player has spare balls
        if (nextWave >= minWaveToTrigger && cooldownWaves == 0 && currentBallCount >= 5) {
            val effectiveChance = if (nextWave >= minWaveToTrigger + 2) {
                (triggerChance * 1.65f).coerceAtMost(0.70f)
            } else {
                triggerChance
            }
            if (random.nextFloat() < effectiveChance) {
                val duration = random.nextInt(3, 6) // 3 to 5 waves of decreasing balls
                val nextBalls = (currentBallCount - 1).coerceAtLeast(minBallCount)
                activeWavesRemaining = duration - 1
                return WaveTransitionResult(
                    newBallCount = nextBalls,
                    ballDelta = nextBalls - currentBallCount,
                    eventUpdate = VoidDrainUpdate.STARTED,
                    wavesRemaining = activeWavesRemaining
                )
            }
        }

        return WaveTransitionResult(
            newBallCount = currentBallCount + 1,
            ballDelta = 1,
            eventUpdate = VoidDrainUpdate.NONE,
            wavesRemaining = 0
        )
    }

    /** Purges an active Void Drain early (e.g., when detonating a color-changing Prism block). */
    fun purgeEarly(random: Random = Random.Default): Boolean {
        if (!isActive) return false
        activeWavesRemaining = 0
        cooldownWaves = random.nextInt(3, 6)
        return true
    }

    fun reset() {
        activeWavesRemaining = 0
        cooldownWaves = 0
    }
}

/**
 * Manages Magnetic Pulse recharge based on score earned:
 * after each activation, Magnetic Pulse recharges to 100% FULL after earning
 * 10% of the player's total score (with a 25-point minimum floor at very low scores).
 */
class PulseChargeManager(
    private val scoreFraction: Float = 0.10f,
    private val minRequiredScore: Int = 25
) {
    var requiredScore: Int = minRequiredScore
        private set

    var earnedScore: Int = minRequiredScore
        private set

    val chargeRatio: Float
        get() = if (requiredScore <= 0) 1f else (earnedScore.toFloat() / requiredScore.toFloat()).coerceIn(0f, 1f)

    val isReady: Boolean
        get() = earnedScore >= requiredScore

    val remainingScore: Int
        get() = (requiredScore - earnedScore).coerceAtLeast(0)

    fun consumePulse(currentTotalScore: Int): Boolean {
        if (!isReady) return false
        requiredScore = kotlin.math.ceil(currentTotalScore * scoreFraction)
            .toInt()
            .coerceAtLeast(minRequiredScore)
        earnedScore = 0
        return true
    }

    /**
     * Adds earned score toward the next Magnetic Pulse charge.
     * Returns true on the exact increment that finishes recharging to 100% FULL.
     */
    fun onScoreAdded(pointsAdded: Int): Boolean {
        if (pointsAdded <= 0 || isReady) return false
        val wasReady = isReady
        earnedScore = (earnedScore + pointsAdded).coerceAtMost(requiredScore)
        return !wasReady && isReady
    }

    fun reset() {
        requiredScore = minRequiredScore
        earnedScore = minRequiredScore
    }
}
