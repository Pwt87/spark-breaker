package com.yourstudio.neonricochet.model

import android.graphics.Color
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Smoothly cycles ball colors in order:
 * Blue shade -> Green shade -> Orange shade -> Purple shade -> back to Blue shade.
 */
object BallColorCycle {
    const val CYCLE_DURATION_SECONDS = 12.0f

    private val coreStops = intArrayOf(
        Color.parseColor("#00B8FF"), // Blue shade
        Color.parseColor("#00E676"), // Green shade
        Color.parseColor("#FF8F00"), // Orange shade
        Color.parseColor("#B347FF"), // Purple shade
    )

    private val edgeStops = intArrayOf(
        Color.parseColor("#003B73"), // Deep blue edge
        Color.parseColor("#004D26"), // Deep green edge
        Color.parseColor("#7A3200"), // Deep orange edge
        Color.parseColor("#4A0E78"), // Deep purple edge
    )

    fun coreColorAt(elapsedSeconds: Float): Int {
        return samplePalette(coreStops, progressFromTime(elapsedSeconds))
    }

    fun edgeColorAt(elapsedSeconds: Float): Int {
        return samplePalette(edgeStops, progressFromTime(elapsedSeconds))
    }

    fun coreColorAtProgress(progress: Float): Int {
        return samplePalette(coreStops, wrapProgress(progress))
    }

    fun edgeColorAtProgress(progress: Float): Int {
        return samplePalette(edgeStops, wrapProgress(progress))
    }

    private fun progressFromTime(elapsedSeconds: Float): Float {
        return wrapProgress(elapsedSeconds / CYCLE_DURATION_SECONDS)
    }

    private fun wrapProgress(progress: Float): Float {
        val wrapped = progress - floor(progress)
        return if (wrapped < 0f) wrapped + 1f else wrapped
    }

    private fun samplePalette(palette: IntArray, progress: Float): Int {
        val count = palette.size
        val scaled = progress * count
        val idx0 = floor(scaled).toInt() % count
        val idx1 = (idx0 + 1) % count
        val rawT = (scaled - floor(scaled)).coerceIn(0f, 1f)
        // Smoothstep eases smoothly through each color stop before gliding to the next
        val t = rawT * rawT * (3f - 2f * rawT)
        return lerpColor(palette[idx0], palette[idx1], t)
    }

    private fun lerpColor(startColor: Int, endColor: Int, t: Float): Int {
        val r = (Color.red(startColor) + (Color.red(endColor) - Color.red(startColor)) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(startColor) + (Color.green(endColor) - Color.green(startColor)) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(startColor) + (Color.blue(endColor) - Color.blue(startColor)) * t).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
