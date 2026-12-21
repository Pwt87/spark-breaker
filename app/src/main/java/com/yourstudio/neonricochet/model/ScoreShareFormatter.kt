package com.yourstudio.neonricochet.model

import java.text.NumberFormat
import java.util.Locale

object ScoreShareFormatter {

    fun formatScore(score: Int): String {
        return NumberFormat.getIntegerInstance(Locale.US).format(score.coerceAtLeast(0))
    }

    fun buildShareText(
        score: Int,
        wave: Int,
        bestScore: Int,
        isNewBest: Boolean,
    ): String {
        val safeScore = score.coerceAtLeast(0)
        val safeWave = wave.coerceAtLeast(1)
        val safeBest = bestScore.coerceAtLeast(safeScore)
        val formattedScore = formatScore(safeScore)
        val formattedBest = formatScore(safeBest)

        return buildString {
            appendLine("⚡ SPARK BREAKER ⚡")
            if (isNewBest && safeScore > 0) {
                appendLine("🏆 Final Score: $formattedScore (NEW BEST!)")
            } else {
                appendLine("🏆 Final Score: $formattedScore")
            }
            appendLine("🌊 Reached Wave $safeWave")
            if (!isNewBest && safeBest > safeScore) {
                appendLine("⭐ Personal Best: $formattedBest")
            }
            append("🔥 Can you beat my score? #SparkBreaker #ArcadeGame")
        }
    }
}
